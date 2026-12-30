package dev.acemagex.instinct.world;

import dev.acemagex.instinct.Instinct;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

/** What goes between a server and one who looks on. Either side may be without it: it is only sent to who can hear it. */
public final class ShowNet {
    /** Raise it when what is sent is read another way. */
    private static final String VERSION = "2";
    private static final int MOST = 262_144;
    /** Creatures one player can have pinned. */
    public static final int PINS = 16;

    private ShowNet() {
    }

    /** A client's half, set by itself as it loads; null on a dedicated server. */
    public interface Client {
        void sheet(Sheet sheet);

        void seen(Seen seen);

        void gone(Gone gone);

        void told(Told told);
    }

    @Nullable public static volatile Client client;

    /** All that a client wants to see, whole each time. No pin and not near: nothing any more. With another {@code anew} than before it has thrown away what it was told, and is told all of it again. */
    public record Ask(int layers, boolean near, List<Integer> pins, int anew) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = named("show_ask");
        static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Ask::layers, ByteBufCodecs.BOOL, Ask::near,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(PINS)), Ask::pins, ByteBufCodecs.VAR_INT, Ask::anew, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** A tree's outline ({@code core.show.Sheet}), under a number. */
    public record Sheet(int number, byte[] is) implements CustomPacketPayload {
        static final Type<Sheet> TYPE = named("show_sheet");
        static final StreamCodec<ByteBuf, Sheet> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Sheet::number, ByteBufCodecs.byteArray(MOST), Sheet::is, Sheet::new);

        @Override
        public Type<Sheet> type() {
            return TYPE;
        }
    }

    /** What changed of a creature since the look before ({@code core.show.Shot}); {@code whole} where none was before. */
    public record Seen(int creature, boolean whole, byte[] news) implements CustomPacketPayload {
        static final Type<Seen> TYPE = named("show_seen");
        static final StreamCodec<ByteBuf, Seen> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Seen::creature, ByteBufCodecs.BOOL, Seen::whole, ByteBufCodecs.byteArray(MOST), Seen::news, Seen::new);

        @Override
        public Type<Seen> type() {
            return TYPE;
        }
    }

    /** A creature is shown no more; {@code left} where it is no longer there to be shown. */
    public record Gone(int creature, boolean left) implements CustomPacketPayload {
        static final Type<Gone> TYPE = named("show_gone");
        static final StreamCodec<ByteBuf, Gone> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Gone::creature, ByteBufCodecs.BOOL, Gone::left, Gone::new);

        @Override
        public Type<Gone> type() {
            return TYPE;
        }
    }

    /** What a command says to its giver's own game, where the choice is kept: a layer's word, or one of these. */
    public record Told(String what, int creature) implements CustomPacketPayload {
        public static final String STATUS = "status";
        public static final String NEAR = "near";
        public static final String OFF = "off";
        public static final String PIN = "pin";
        /** What its own drawing takes. */
        public static final String COST = "cost";
        /** It may not see any of this. */
        public static final String REFUSED = "refused";
        static final Type<Told> TYPE = named("show_told");
        static final StreamCodec<ByteBuf, Told> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(32), Told::what, ByteBufCodecs.VAR_INT, Told::creature, Told::new);

        @Override
        public Type<Told> type() {
            return TYPE;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> named(final String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, name));
    }

    static void register(final RegisterPayloadHandlersEvent e, final BiConsumer<ServerPlayer, Ask> asked) {
        final PayloadRegistrar to = e.registrar(VERSION).optional();
        to.playToServer(Ask.TYPE, Ask.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer who) asked.accept(who, p);
        });
        to.playToClient(Sheet.TYPE, Sheet.CODEC, (p, c) -> {
            if (client != null) client.sheet(p);
        });
        to.playToClient(Seen.TYPE, Seen.CODEC, (p, c) -> {
            if (client != null) client.seen(p);
        });
        to.playToClient(Gone.TYPE, Gone.CODEC, (p, c) -> {
            if (client != null) client.gone(p);
        });
        to.playToClient(Told.TYPE, Told.CODEC, (p, c) -> {
            if (client != null) client.told(p);
        });
    }
}
