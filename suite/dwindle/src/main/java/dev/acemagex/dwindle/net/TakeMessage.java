package dev.acemagex.dwindle.net;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.hands.Hands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A tiny player held the button on this tiny block: the game tells the server only which real block that was. The server looks for itself whether they may. */
public record TakeMessage(BlockPos pos, int spot) implements CustomPacketPayload {

    public static final Type<TakeMessage> TYPE = new Type<>(Dwindle.id("take"));

    private static final StreamCodec<RegistryFriendlyByteBuf, TakeMessage> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, TakeMessage::pos, ByteBufCodecs.VAR_INT, TakeMessage::spot, TakeMessage::new);

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (m, context) -> {
            if (context.player() instanceof ServerPlayer player) Hands.asked(player, m.pos(), m.spot());
        });
    }

    @Override
    public Type<TakeMessage> type() {
        return TYPE;
    }
}
