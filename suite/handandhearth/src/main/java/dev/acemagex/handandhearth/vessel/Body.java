package dev.acemagex.handandhearth.vessel;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What the block of a vessel is like: a tub that stands in the middle of its block. All in blocks, from the middle of its foot.
 *
 * @param height how high its rim is, 1 at most
 * @param inset  how far its sides are from the block's
 * @param holds  how much of a fluid it holds, in thousandths of a bucket
 * @param lidded whether it has a lid
 */
public record Body(double height, double inset, int holds, boolean lidded) {

    /** How high what is on its rim reaches, for the crosshair. */
    static final double RIM = 0.0625;
    /** An open lid leans on the back: this much of the vessel's breadth, and this high. */
    private static final double LEANS = 0.75;
    private static final double LEANS_HIGH = 0.375;
    /** The arrow lies on the rim before the mouth. */
    private static final double ARROW = 0.25;

    public Body {
        if (!(height > 0 && height <= 1)) throw new IllegalArgumentException("a vessel is up to 1 high, not " + height);
        if (!(inset >= 0 && inset <= 0.25)) throw new IllegalArgumentException("a vessel's sides are 0 to 0.25 from its block's, not " + inset);
        if (holds < 1) throw new IllegalArgumentException("a vessel holds something, not " + holds);
    }

    private double wide() {
        return 1 - 2 * inset;
    }

    /** The mouth, all but the front of it, where the arrow is; or all of it under a lid. */
    AABB mouth(final Direction front, final boolean shut) {
        final AABB all = AABB.ofSize(new Vec3(0, height + RIM / 2, 0), wide(), RIM, wide());
        return shut ? all : all.contract(front.getStepX() * ARROW, 0, front.getStepZ() * ARROW);
    }

    /** The lid that lies on it, or leans on its back. */
    AABB lid(final Direction front, final boolean shut) {
        if (shut) return mouth(front, true);
        final double back = wide() / 2 - RIM / 2;
        final double broad = wide() * LEANS;
        return AABB.ofSize(new Vec3(-front.getStepX() * back, height + LEANS_HIGH / 2, -front.getStepZ() * back),
                front.getAxis() == Direction.Axis.X ? RIM : broad, LEANS_HIGH, front.getAxis() == Direction.Axis.Z ? RIM : broad);
    }

    /** The arrow that sends what is finished on. */
    AABB arrow(final Direction front) {
        final double at = wide() / 2 - ARROW / 2;
        return AABB.ofSize(new Vec3(front.getStepX() * at, height + RIM / 2, front.getStepZ() * at), ARROW, RIM, ARROW);
    }
}
