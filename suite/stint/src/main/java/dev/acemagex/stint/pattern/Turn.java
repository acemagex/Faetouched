package dev.acemagex.stint.pattern;

import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * One of the 48 ways to turn or mirror a cube of cells onto itself: each coordinate of the result is one of the
 * original's, kept or negated ({@code x' = sx * original[ax]}, and so on). Whole numbers only, so any number of turns is
 * exact. Pure.
 */
public record Turn(int ax, int ay, int az, int sx, int sy, int sz) {

    public static final Turn NONE = new Turn(0, 1, 2, 1, 1, 1);

    /** One quarter turn about an axis, counter-clockwise seen from its positive end. */
    private static Turn quarter(final Direction.Axis axis) {
        return switch (axis) {
            case X -> new Turn(0, 2, 1, 1, -1, 1);
            case Y -> new Turn(2, 1, 0, 1, 1, -1);
            case Z -> new Turn(1, 0, 2, -1, 1, 1);
        };
    }

    /** Quarter turns about an axis; negative ones go clockwise. */
    public static Turn about(final Direction.Axis axis, final int quarters) {
        Turn t = NONE;
        for (int i = 0; i < Math.floorMod(quarters, 4); i++) t = t.then(quarter(axis));
        return t;
    }

    /** Mirrored along an axis (its left becomes its right). */
    public static Turn mirror(final Direction.Axis axis) {
        return switch (axis) {
            case X -> new Turn(0, 1, 2, -1, 1, 1);
            case Y -> new Turn(0, 1, 2, 1, -1, 1);
            case Z -> new Turn(0, 1, 2, 1, 1, -1);
        };
    }

    public Vec3i apply(final Vec3i v) {
        return new Vec3i(sx * on(v, ax), sy * on(v, ay), sz * on(v, az));
    }

    /** This one, then another. */
    public Turn then(final Turn next) {
        return new Turn(axis(next.ax), axis(next.ay), axis(next.az), next.sx * sign(next.ax), next.sy * sign(next.ay), next.sz * sign(next.az));
    }

    private int axis(final int i) {
        return i == 0 ? ax : i == 1 ? ay : az;
    }

    private int sign(final int i) {
        return i == 0 ? sx : i == 1 ? sy : sz;
    }

    private static int on(final Vec3i v, final int axis) {
        return axis == 0 ? v.getX() : axis == 1 ? v.getY() : v.getZ();
    }
}
