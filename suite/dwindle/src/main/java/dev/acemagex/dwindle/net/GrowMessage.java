package dev.acemagex.dwindle.net;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.tiny.WayBack;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** A player pressed the key to grow back. It carries nothing: the server knows who they are, and how small. */
public record GrowMessage() implements CustomPacketPayload {

    public static final Type<GrowMessage> TYPE = new Type<>(Dwindle.id("grow"));

    private static final StreamCodec<RegistryFriendlyByteBuf, GrowMessage> CODEC = StreamCodec.unit(new GrowMessage());

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (m, context) -> {
            if (context.player() instanceof ServerPlayer player) WayBack.pressed(player);
        });
    }

    @Override
    public Type<GrowMessage> type() {
        return TYPE;
    }
}
