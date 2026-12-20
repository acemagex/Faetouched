package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where a {@link PickShape} was hit, in the shape's own frame: the point, the face of the box it entered through, the
 * box's index ({@code part}; a cell's index for a cell grid later), and how far along the tested segment (0 to 1).
 *
 * <p>Since 0.10.0.
 */
public record ShapeHit(Vec3 point, Direction face, int part, double fraction) {
    public ShapeHit {
        Objects.requireNonNull(point, "point");
        Objects.requireNonNull(face, "face");
        if (part < 0) throw new IllegalArgumentException("a hit's part is 0 or more, not " + part);
    }
}
