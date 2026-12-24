package dev.acemagex.stint.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.AnchorFrames;
import java.util.Objects;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.phys.Vec3;

/**
 * A flat place to trace on that is no whole block face (a round trunk's side, thinner or thicker than its block), given by
 * a path source beside its paths ({@link TracePathSource#surface}): an upright or lying rectangle by the middle of its
 * front, the way it faces, and how wide (along the face's u) and how high (along its v) it is, each up to {@link #MAX}
 * blocks. The paths lie on it. What is solid in front of it hides it, as anything. Since Stint 0.17.0.
 */
public record TraceSurface(Vec3 centre, Direction side, double width, double height) {

    /** Blocks a surface measures at most, each way. */
    public static final double MAX = 4;
    private static final double MIN = 0.1;

    public TraceSurface {
        Objects.requireNonNull(centre, "centre");
        Objects.requireNonNull(side, "side");
        if (!(width >= MIN && width <= MAX && height >= MIN && height <= MAX)) {
            throw new IllegalArgumentException("a surface to trace on measures " + MIN + " to " + MAX + " blocks each way, not " + width + " by " + height);
        }
    }

    /** A point of it in the world, so far from its middle along the face's u and v ({@link AnchorFrames}), in blocks. */
    public Vec3 point(final double u, final double v) {
        return centre.add(AnchorFrames.uAxis(side).scale(u)).add(AnchorFrames.vAxis(side).scale(v));
    }

    /** The same surface, whole blocks away. */
    public TraceSurface moved(final Vec3i by) {
        return new TraceSurface(centre.add(by.getX(), by.getY(), by.getZ()), side, width, height);
    }

    public static final Codec<TraceSurface> CODEC = RecordCodecBuilder.create(i -> i.group(
            Vec3.CODEC.fieldOf("centre").forGetter(TraceSurface::centre),
            Direction.CODEC.fieldOf("side").forGetter(TraceSurface::side),
            Codec.DOUBLE.fieldOf("width").forGetter(TraceSurface::width),
            Codec.DOUBLE.fieldOf("height").forGetter(TraceSurface::height)).apply(i, TraceSurface::new));
}
