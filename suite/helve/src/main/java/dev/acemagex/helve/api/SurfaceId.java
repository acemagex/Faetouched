package dev.acemagex.helve.api;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One surface in a level: the kind its owner gives it, and the block it is at or nearest to. A surface that hangs in the air names
 * the block space it hangs in; no block needs to be there.
 */
public record SurfaceId(ResourceLocation kind, BlockPos pos) {

    public static final StreamCodec<ByteBuf, SurfaceId> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, SurfaceId::kind, BlockPos.STREAM_CODEC, SurfaceId::pos, SurfaceId::new);

    public SurfaceId {
        Objects.requireNonNull(kind, "kind");
        pos = Objects.requireNonNull(pos, "pos").immutable();
    }
}
