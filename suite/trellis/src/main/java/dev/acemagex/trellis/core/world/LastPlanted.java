package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.TileState.Top;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The species a player planted last from their garden's hand: it lies in the middle of the seed ring, and the row by the
 * crosshair names it. Never a crossbreed bred there. Until they leave the server; their game is told each time it changes.
 */
public record LastPlanted(String species) implements CustomPacketPayload {

    public static final Type<LastPlanted> TYPE = new Type<>(Trellis.id("last_planted"));
    static final StreamCodec<ByteBuf, LastPlanted> CODEC = ByteBufCodecs.STRING_UTF8.map(LastPlanted::new, LastPlanted::species);

    /** The server's: each player's. */
    private static final Map<UUID, String> OF = new HashMap<>();
    /** The client's: its own player's, empty for none. */
    private static volatile String here = "";

    static void register(final RegisterPayloadHandlersEvent e) {
        e.registrar("1").playToClient(TYPE, CODEC, (p, ctx) -> here = p.species());
    }

    /** Null for a player who planted none. Server thread. */
    public static String of(final ServerPlayer player) {
        return OF.get(player.getUUID());
    }

    /** After the act, which may have been refused. A bred seed is no kind to plant again by a second click. */
    public static void planted(final ServerPlayer player, final GardenSession garden, final GardenAct.Plant act) {
        final boolean stands = garden.tile(act.tile()).top() instanceof Top.Plant p && p.species().equals(act.species());
        if (stands && !act.bred() && !act.species().equals(OF.put(player.getUUID(), act.species()))) PacketDistributor.sendToPlayer(player, new LastPlanted(act.species()));
    }

    public static void forget(final UUID player) {
        OF.remove(player);
    }

    static void forgetAll() {
        OF.clear();
    }

    /** What the server last told this client. */
    public static String here() {
        return here;
    }

    /** This client left its server. */
    public static void left() {
        here = "";
    }

    @Override
    public Type<LastPlanted> type() {
        return TYPE;
    }
}
