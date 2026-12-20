package dev.acemagex.knack.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * {@code knack:format}: a payload type that is never sent. It exists for its version, the network form of
 * {@code knack:knacks} and of the {@code knack:definitions} channel: NeoForge compares every required payload's version
 * when a client logs in, so a client whose Knack writes another network form is stopped at login with NeoForge's own
 * message, instead of misreading every stack (as Qualia's {@code qualia:format}).
 */
public record FormatPayload() implements CustomPacketPayload {

    /** The network form's version. Raise it whenever {@code KnackSlots.STREAM_CODEC} or the channel's form changes. */
    public static final String NETWORK_FORMAT = "1";
    public static final Type<FormatPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("knack", "format"));
    public static final StreamCodec<ByteBuf, FormatPayload> STREAM_CODEC = StreamCodec.unit(new FormatPayload());

    public static void register(final RegisterPayloadHandlersEvent event) {
        event.registrar(NETWORK_FORMAT).playToClient(TYPE, STREAM_CODEC, (payload, context) -> {
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
