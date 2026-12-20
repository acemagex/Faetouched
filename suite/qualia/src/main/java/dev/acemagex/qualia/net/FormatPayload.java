package dev.acemagex.qualia.net;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * {@code qualia:format}: a payload type that is never sent. It exists for its version, the network form of
 * {@code qualia:values}: NeoForge compares every required payload's version when a client logs in, so a client whose
 * Qualia writes another network form is stopped at login with NeoForge's own message, instead of being disconnected by a
 * stack it cannot decode.
 */
public record FormatPayload() implements CustomPacketPayload {

    /**
     * The network form's version. Raise it whenever {@code QualiaValues.STREAM_CODEC} changes, or a client of an older
     * Qualia could not read what the server sends: "2" since 0.4.0 (the entity attachment's sync, and quale files that
     * list {@code entity}, which a 0.3.0 client refuses); "3" since 0.5.0 (the {@code qualia:effect_files} channel,
     * which a 0.4.0 client would skip, leaving its tooltips without the item modifiers the server applies); "4" since
     * 0.8.0 (the {@code qualia:carry_files} channel, the two recipe ingredient types and the {@code qualia:demand}
     * marker, which a 0.7.0 client does not know); "5" since 0.9.0 (a synced effect or carry file whose rule carries a
     * {@code heddle_} key, which a 0.8 client would misread, since its Heddle hands that key to the type's
     * {@code parse}; no merge crosses the network, and {@code QualiaValues.STREAM_CODEC}'s bytes are unchanged).
     */
    public static final String NETWORK_FORMAT = "5";
    public static final Type<FormatPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("qualia", "format"));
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
