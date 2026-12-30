package dev.acemagex.instinct.world;

import dev.acemagex.instinct.Instinct;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Rim;
import dev.acemagex.instinct.way.Surface;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/**
 * Tells each player's own game the shape of a guarded land as they come near it, once, and when it is one no more: so their game can
 * show its edge by itself. It is only sent to a game that can hear it.
 */
public final class GuardNet {
    /** Raise it when what is sent is read another way. */
    private static final String VERSION = "1";
    /** Heights in the largest land that is read. */
    private static final int MOST = 1 << 16;
    /** Blocks from the edge at which it is told, well before it can be seen, and at which it is forgotten. */
    private static final double NEAR = Rim.FAR + 40;
    private static final double AWAY = NEAR + 32;

    /** A client's half, set by itself as it loads; null on a dedicated server. */
    public interface Client {
        void near(Near land);

        void gone(UUID guardian);
    }

    @Nullable public static volatile Client client;

    /** The land of a guardian: a sphere round its home, and the heights of the bare land that cut it off, null where nothing does. */
    public record Near(UUID guardian, Vec3 home, double radius, double under, double free, int @Nullable [] heights) implements CustomPacketPayload {
        static final Type<Near> TYPE = named("guard_near");
        static final StreamCodec<ByteBuf, Near> CODEC = StreamCodec.of((b, n) -> {
            UUIDUtil.STREAM_CODEC.encode(b, n.guardian);
            for (final double d : new double[] {n.home.x, n.home.y, n.home.z, n.radius, n.under, n.free}) b.writeDouble(d);
            VarInt.write(b, n.heights == null ? 0 : n.heights.length + 1);
            if (n.heights != null) for (final int h : n.heights) VarInt.write(b, h << 1 ^ h >> 31); // small below 0 too
        }, b -> {
            final UUID guardian = UUIDUtil.STREAM_CODEC.decode(b);
            final Vec3 home = new Vec3(b.readDouble(), b.readDouble(), b.readDouble());
            final double radius = b.readDouble();
            final double under = b.readDouble();
            final double free = b.readDouble();
            final int many = VarInt.read(b) - 1;
            if (many > MOST) throw new DecoderException("a guarded land of " + many + " heights");
            final int[] heights = many < 0 ? null : new int[many];
            for (int i = 0; i < many; i++) {
                final int h = VarInt.read(b);
                heights[i] = h >>> 1 ^ -(h & 1);
            }
            return new Near(guardian, home, radius, under, free, heights);
        });

        /** Its shape as the server has it. */
        public Area area() {
            final Area whole = new Area(home.x, home.y, home.z, radius, under, free);
            return heights == null ? whole : whole.on(new Surface(home.x, home.z, radius, heights));
        }

        @Override
        public Type<Near> type() {
            return TYPE;
        }
    }

    /** It is far off, or guarded no more. */
    public record Gone(UUID guardian) implements CustomPacketPayload {
        static final Type<Gone> TYPE = named("guard_gone");
        static final StreamCodec<ByteBuf, Gone> CODEC = UUIDUtil.STREAM_CODEC.map(Gone::new, Gone::guardian);

        @Override
        public Type<Gone> type() {
            return TYPE;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> named(final String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, name));
    }

    static void register(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar to = e.registrar(VERSION).optional();
        to.playToClient(Near.TYPE, Near.CODEC, (p, c) -> {
            if (client != null) client.near(p);
        });
        to.playToClient(Gone.TYPE, Gone.CODEC, (p, c) -> {
            if (client != null) client.gone(p.guardian);
        });
    }

    // ---- who was told what ----

    /** What each player's game knows, and how much of its land was unread as it was told. */
    private final Map<UUID, Map<Guarded, Integer>> told = new HashMap<>();

    /** Tells a player what is new about the land near them. */
    void look(final ServerPlayer p, final Guardians here) {
        Map<Guarded, Integer> known = told.get(p.getUUID());
        if (known == null && here.none()) return;
        if (known != null) {
            known.keySet().removeIf(g -> {
                if (here.by(g.guardian) == g && !g.open && g.gap(p.position()) <= AWAY) return false;
                send(p, new Gone(g.guardian));
                return true;
            });
        }
        for (final Guarded g : here.all()) {
            if (g.open) continue;
            final Integer then = known == null ? null : known.get(g);
            final int unread = g.land == null ? 0 : g.land.unread();
            if (then != null && (then == unread || unread > 0) || then == null && g.gap(p.position()) > NEAR) continue;
            if (known == null) told.put(p.getUUID(), known = new HashMap<>());
            known.put(g, unread);
            send(p, g.near());
        }
        if (known != null && known.isEmpty()) told.remove(p.getUUID());
    }

    private static void send(final ServerPlayer to, final CustomPacketPayload what) {
        if (to.connection != null && to.connection.hasChannel(what)) PacketDistributor.sendToPlayer(to, what);
    }

    /** Their game has forgotten it all: they left, or are in another world. */
    void forget(final UUID player) {
        told.remove(player);
    }

    void clear() {
        told.clear();
    }

    /** What a player's game was told, for a row. */
    Map<Guarded, Integer> told(final UUID player) {
        return told.getOrDefault(player, Map.of());
    }
}
