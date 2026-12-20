package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;

/**
 * A prop's own pick volume: a shape in the prop's posed frame (model units, so it follows the prop's scale and pivot),
 * and what it takes. Stored {@code { "shape": <shape>, "input": <input> }}.
 *
 * <p>Since 0.10.0.
 */
public record PickSpec(PickShape shape, PickInput input) {
    public PickSpec {
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(input, "input");
    }

    public static final Codec<PickSpec> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            PickShape.CODEC.fieldOf("shape").forGetter(PickSpec::shape),
            PickInput.CODEC.fieldOf("input").forGetter(PickSpec::input)).apply(i, PickSpec::new)));

    public static final StreamCodec<ByteBuf, PickSpec> STREAM_CODEC = StreamCodec.composite(
            PickShape.STREAM_CODEC, PickSpec::shape, PickInput.STREAM_CODEC, PickSpec::input, PickSpec::new);
}
