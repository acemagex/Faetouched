package dev.acemagex.stint.api;

import java.util.Objects;
import net.minecraft.world.phys.Vec3;

/**
 * One point of a path {@code stint:trace} follows (since 0.7.0, docs/api-sketch-0.7.md, 5.2): where it is in the world,
 * and the outward normal of the surface it lies on (for drawing; {@link Vec3#ZERO} when unknown). A record, so a field
 * may join with a default.
 */
public record TracePoint(Vec3 at, Vec3 normal) {
    public TracePoint {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(normal, "normal");
    }
}
