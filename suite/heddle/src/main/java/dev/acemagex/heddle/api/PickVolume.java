package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;

/**
 * A surface to pick that carries no model (a face where a spike may go, a workpiece to chip, a surface to trace on):
 * a shape at an anchor, posed as a prop is (the shape in the posed frame's own units), and what it takes. Stored
 * {@code { "key", "at": <anchor>, "pose"?: <pose>, "shape": <shape>, "input": <input> }}.
 *
 * <p>Since 0.10.0.
 */
public record PickVolume(String key, Anchor at, PropPose pose, PickShape shape, PickInput input) {
    public PickVolume {
        FormCodecs.checkKey("a pick volume's", key);
        Objects.requireNonNull(at, "at");
        // 0.11.0: a pick reports its hit in a face, zone or entity frame; a free point has none to report in
        if (at instanceof Anchor.Point) throw new IllegalArgumentException("a pick volume sits on a face, zone point or entity point, not a free point");
        Objects.requireNonNull(pose, "pose");
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(input, "input");
    }

    public static final Codec<PickVolume> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            FormCodecs.KEY_CODEC.fieldOf("key").forGetter(PickVolume::key),
            Anchor.CODEC.fieldOf("at").forGetter(PickVolume::at),
            PropPose.CODEC.optionalFieldOf("pose", PropPose.DEFAULT).forGetter(PickVolume::pose),
            PickShape.CODEC.fieldOf("shape").forGetter(PickVolume::shape),
            PickInput.CODEC.fieldOf("input").forGetter(PickVolume::input)).apply(i, PickVolume::new)));

    public static final StreamCodec<ByteBuf, PickVolume> STREAM_CODEC = StreamCodec.composite(
            FormCodecs.KEY_STREAM, PickVolume::key, Anchor.STREAM_CODEC, PickVolume::at, PropPose.STREAM_CODEC, PickVolume::pose,
            PickShape.STREAM_CODEC, PickVolume::shape, PickInput.STREAM_CODEC, PickVolume::input, PickVolume::new);
}
