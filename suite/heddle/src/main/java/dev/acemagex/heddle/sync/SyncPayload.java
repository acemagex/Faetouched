package dev.acemagex.heddle.sync;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code heddle:sync}: one channel's value, encoded by the channel's own codec, prefixed by its length, so a
 * client that does not know the channel can skip the bytes.
 */
public record SyncPayload(ResourceLocation channel, byte[] data) implements CustomPacketPayload {

    public static final Type<SyncPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("heddle", "sync"));
    /** Heddle refuses to send a value larger than this; the game's limit for the payload's body is 1,048,576. */
    public static final int MAX_VALUE_BYTES = 1_000_000;

    public static final StreamCodec<ByteBuf, SyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                ResourceLocation.STREAM_CODEC.encode(buf, p.channel());
                FriendlyByteBuf.writeByteArray(buf, p.data());
            },
            buf -> new SyncPayload(ResourceLocation.STREAM_CODEC.decode(buf), FriendlyByteBuf.readByteArray(buf, MAX_VALUE_BYTES)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
