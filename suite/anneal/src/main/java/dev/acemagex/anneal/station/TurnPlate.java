package dev.acemagex.anneal.station;

import dev.acemagex.anneal.Anneal;
import dev.acemagex.heddle.api.TouchKind;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * {@code anneal:turn_plate}, client to server: how far the smith has turned the plate on an anvil, sent some ten times a second while
 * they turn it and once as they let go, or with {@code lift} that a short press of the use key was meant to lift it off.
 */
public record TurnPlate(BlockPos pos, float turn, boolean lift) implements CustomPacketPayload {

    /** The network form's version; raise it whenever the form changes. */
    private static final String FORMAT = "1";
    /** A little more than the game's own reach: the smith may sway while the message is on its way. */
    private static final double SLACK = 1;
    public static final Type<TurnPlate> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Anneal.MOD_ID, "turn_plate"));
    private static final StreamCodec<ByteBuf, TurnPlate> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, TurnPlate::pos,
            ByteBufCodecs.FLOAT, TurnPlate::turn, ByteBufCodecs.BOOL, TurnPlate::lift, TurnPlate::new);

    public static void register(final RegisterPayloadHandlersEvent e) {
        e.registrar(FORMAT).playToServer(TYPE, STREAM_CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer player) m.taken(player);
        });
    }

    /** Whether a player's own click could reach this anvil and would be let through: neither message comes by the game's own way, which asks both. */
    public static boolean near(final ServerPlayer player, final BlockPos anvil) {
        return player.canInteractWithBlock(anvil, SLACK) && player.level().mayInteract(player, anvil);
    }

    /** What the server does with one. */
    public void taken(final ServerPlayer player) {
        if (!Float.isFinite(turn) || player.isSpectator() || !player.isAlive() || StationBlock.machine(player) || !near(player, pos)) return;
        if (!player.level().isLoaded(pos) || !(player.level().getBlockEntity(pos) instanceof AnvilEntity anvil) || anvil.plate().isEmpty()) return;
        if (lift) ((SmithsAnvilBlock) anvil.getBlockState().getBlock()).used(player, anvil, net.minecraft.core.Direction.UP);
        else if (StationBlock.may(player, pos, TouchKind.INTERACT)) anvil.turn(turn);
    }

    @Override
    public Type<TurnPlate> type() {
        return TYPE;
    }
}
