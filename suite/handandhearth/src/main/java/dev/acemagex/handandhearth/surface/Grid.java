package dev.acemagex.handandhearth.surface;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The places on a block's flat top, in rows. The first is at the front on the left, as somebody who stands before the block sees
 * it, and the rows go back from there.
 *
 * @param across how many side by side
 * @param deep   how many rows
 * @param height how high the top is, in blocks
 * @param margin how much of the top stays free along each edge, in blocks
 */
public record Grid(int across, int deep, double height, double margin) {

    /** What fits on one of Helve's surfaces, and leaves room for its arrow. */
    public static final int MOST = 40;

    public Grid {
        if (across < 1 || deep < 1 || across * deep > MOST) throw new IllegalArgumentException("a surface has 1 to " + MOST + " places, not " + across + " by " + deep);
        if (!(height > 0 && height <= 1)) throw new IllegalArgumentException("a surface's top is above 0 and at most 1 block high, not " + height);
        if (!(margin >= 0 && margin <= 0.4)) throw new IllegalArgumentException("a surface's margin is 0 to 0.4 blocks, not " + margin);
    }

    public int count() {
        return across * deep;
    }

    /** How wide a place is, from side to side. */
    double wide() {
        return (1 - 2 * margin) / across;
    }

    /** How deep it is, from front to back. */
    double back() {
        return (1 - 2 * margin) / deep;
    }

    /** The middle of a place on the top, from the middle of the block's floor. */
    Vec3 at(final int slot, final Direction front) {
        final double right = -0.5 + margin + (slot % across + 0.5) * wide();
        final double ahead = 0.5 - margin - (slot / across + 0.5) * back();
        return turned(right, height, ahead, front);
    }

    /** What the crosshair must meet to be at a place, so high. */
    AABB box(final int slot, final Direction front, final double high) {
        return box(at(slot, front), wide(), back(), high, front);
    }

    static AABB box(final Vec3 middle, final double wide, final double back, final double high, final Direction front) {
        final boolean sideways = front.getAxis() == Direction.Axis.X;
        return AABB.ofSize(middle.add(0, high / 2, 0), sideways ? back : wide, high, sideways ? wide : back);
    }

    /** A point so far to the right and towards the front, for a block whose front is that way. */
    static Vec3 turned(final double right, final double up, final double ahead, final Direction front) {
        return switch (front) {
            case WEST -> new Vec3(-ahead, up, right);
            case NORTH -> new Vec3(-right, up, -ahead);
            case EAST -> new Vec3(ahead, up, -right);
            default -> new Vec3(right, up, ahead);
        };
    }
}
