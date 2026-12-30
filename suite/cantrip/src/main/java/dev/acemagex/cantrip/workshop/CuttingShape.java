package dev.acemagex.cantrip.workshop;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where the things on a cutting block are, in blocks from the middle of its bottom, laid out for the side it was placed from. Every size is a placeholder. */
final class CuttingShape {

    static final String RAW = "raw";
    static final String TRAY = "tray";
    static final String SEND = "send";

    static final double TOP = 12 / 16.0;
    static final float RAW_SCALE = 0.45F;
    static final float TRAY_SCALE = 0.26F;
    static final float MARK_SCALE = 0.3F;

    private static final double RAW_HALF = 0.22;
    private static final double TRAY_HALF = 0.13;
    private static final double LYING = 0.06;
    private static final double APART = 0.34;
    private static final double ARC_UP = 0.6;
    private static final double ARC_FALLS = 0.03;

    private CuttingShape() {
    }

    /** A point, for one who stands before the block's front: to their right, up from the bottom, and towards them. */
    static Vec3 at(final Direction front, final double right, final double up, final double near) {
        final Direction r = front.getCounterClockWise();
        return new Vec3(r.getStepX() * right + front.getStepX() * near, up, r.getStepZ() * right + front.getStepZ() * near);
    }

    static Vec3 raw(final Direction front) {
        return at(front, 0.08, TOP + LYING / 2, -0.15);
    }

    static AABB rawBox(final Direction front) {
        return AABB.ofSize(raw(front), 2 * RAW_HALF, LYING, 2 * RAW_HALF);
    }

    static Vec3 tray(final Direction front) {
        return at(front, -0.3, TOP + LYING / 2, 0.3);
    }

    static AABB trayBox(final Direction front) {
        return AABB.ofSize(tray(front), 2 * TRAY_HALF, LYING, 2 * TRAY_HALF);
    }

    /** The arrow beside the tray, never over it: a click on the gems themselves takes them by hand. */
    static Vec3 arrow(final Direction front) {
        return at(front, 0.05, TOP + LYING, 0.34);
    }

    /** @param from how many places from the arc's middle, to the right */
    static Vec3 mark(final Direction front, final double from) {
        return at(front, from * APART, TOP + ARC_UP - ARC_FALLS * from * from, 0);
    }
}
