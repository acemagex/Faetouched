package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where a model sits in its anchor's frame ({@link AnchorFrames}): moved by {@code offset} (blocks, in the anchor's
 * frame), turned by {@code turn} (degrees: yaw about y, then pitch about x, then roll about z, as vanilla's entities
 * turn), scaled by {@code scale} about its {@code pivot} (the model's own point, in model units, that sits on the
 * anchor). Stored {@code { "offset"?: [x, y, z], "turn"?: [x, y, z], "scale"?: 1, "pivot"?: [x, y, z] }}, each
 * defaulting to {@link #DEFAULT}'s.
 *
 * <p>Since 0.10.0.
 */
public record PropPose(Vec3 offset, Vector3f turn, float scale, Vec3 pivot) {

    /** No move, no turn, scale 1, the model's floor centre (0.5, 0, 0.5) on the anchor. */
    public static final PropPose DEFAULT = new PropPose(Vec3.ZERO, new Vector3f(), 1F, new Vec3(0.5, 0, 0.5));

    public PropPose {
        Objects.requireNonNull(offset, "offset");
        turn = new Vector3f(Objects.requireNonNull(turn, "turn"));
        Objects.requireNonNull(pivot, "pivot");
        if (!(scale > 0 && scale <= 16)) throw new IllegalArgumentException("a pose's scale is above 0 and at most 16, not " + scale);
        if (offset.length() > 64) throw new IllegalArgumentException("a pose's offset reaches at most 64 blocks, not " + offset.length());
    }

    @Override
    public Vector3f turn() {
        return new Vector3f(turn);
    }

    /** The turn as a rotation. */
    public Quaternionf rotation() {
        return new Quaternionf().rotateYXZ((float) Math.toRadians(turn.y), (float) Math.toRadians(turn.x), (float) Math.toRadians(turn.z));
    }

    public PropPose withOffset(final Vec3 o) {
        return new PropPose(o, turn, scale, pivot);
    }

    public PropPose withScale(final float s) {
        return new PropPose(offset, turn, s, pivot);
    }

    public PropPose withTurn(final Vector3f t) {
        return new PropPose(offset, t, scale, pivot);
    }

    /** A pose worked out between two: offset, scale and pivot in a straight line, the turn by the shorter arc. */
    public record Between(Vec3 offset, Quaternionf rotation, float scale, Vec3 pivot) {
        public Between {
            rotation = new Quaternionf(rotation);
        }

        @Override
        public Quaternionf rotation() {
            return new Quaternionf(rotation);
        }

        public static Between of(final PropPose p) {
            return new Between(p.offset(), p.rotation(), p.scale(), p.pivot());
        }
    }

    /** The pose a share {@code s} of the way from {@code from} to {@code to} (0 is {@code from}). */
    public static Between lerp(final PropPose from, final PropPose to, final double s) {
        final float f = (float) s;
        return new Between(from.offset().lerp(to.offset(), s), from.rotation().slerp(to.rotation(), f),
                from.scale() + (to.scale() - from.scale()) * f, from.pivot().lerp(to.pivot(), s));
    }

    public static final Codec<PropPose> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Vec3.CODEC.optionalFieldOf("offset", Vec3.ZERO).forGetter(PropPose::offset),
            FormCodecs.VECTOR3F_CODEC.optionalFieldOf("turn", new Vector3f()).forGetter(PropPose::turn),
            Codec.floatRange(Float.MIN_VALUE, 16F).optionalFieldOf("scale", 1F).forGetter(PropPose::scale),
            Vec3.CODEC.optionalFieldOf("pivot", DEFAULT.pivot()).forGetter(PropPose::pivot)).apply(i, PropPose::new)));

    /** Sent as ten floats: offset, turn, scale, pivot (40 bytes). */
    public static final StreamCodec<ByteBuf, PropPose> STREAM_CODEC = StreamCodec.of((b, p) -> {
        FormCodecs.VEC3_FLOATS.encode(b, p.offset());
        FormCodecs.VECTOR3F_STREAM.encode(b, p.turn);
        b.writeFloat(p.scale());
        FormCodecs.VEC3_FLOATS.encode(b, p.pivot());
    }, b -> new PropPose(FormCodecs.VEC3_FLOATS.decode(b), FormCodecs.VECTOR3F_STREAM.decode(b), b.readFloat(), FormCodecs.VEC3_FLOATS.decode(b)));
}
