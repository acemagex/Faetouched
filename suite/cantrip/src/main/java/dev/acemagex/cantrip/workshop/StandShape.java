package dev.acemagex.cantrip.workshop;

import java.util.OptionalInt;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Where each part of a staff on its stand is, in blocks from the middle of the stand's bottom. Every size is a placeholder until the art is there. */
final class StandShape {

    static final String SHAFT = "shaft";
    static final String HEAD = "head";
    static final String GRIP = "grip";
    static final String TURN = "turn";
    static final String REMAINS = "remains";
    private static final String FACE = "face_";

    /** The top of the block itself. */
    static final double TOP = 4 / 16.0;
    /** The staff's picture runs from corner to corner, so it is rolled upright. */
    static final float STAFF_SCALE = 1.5F;
    static final float STAFF_ROLL = 45;
    static final double HALF = STAFF_SCALE * Math.sqrt(2) / 2;
    static final double TIP = TOP + 2 * HALF;
    static final float GEM_SCALE = 0.3F;
    static final float REMAINS_SCALE = 0.35F;

    private static final double THIN = 0.1;
    private static final double GRIP_TOP = TOP + 0.7;
    private static final double SHAFT_TOP = TOP + 1.7;
    private static final double RING_TOP = TOP + 0.06;
    private static final double RING = 0.35;
    private static final double GEM_OUT = 0.24;
    private static final double GEM_UP = TOP + HALF * 1.4;

    private StandShape() {
    }

    static String face(final int i) {
        return FACE + i;
    }

    /** The staff's face that a part is of. */
    static OptionalInt face(final String part) {
        return part.length() == FACE.length() + 1 && part.startsWith(FACE) ? OptionalInt.of(part.charAt(FACE.length()) - '0') : OptionalInt.empty();
    }

    /** Where the staff's faces point, the first one to {@code front} and the others round from it. */
    static Direction side(final Direction front, final int face) {
        return Direction.from2DDataValue(front.get2DDataValue() + face);
    }

    /** A thing's turn about the upright axis when its front, which is south as it is drawn, points there. */
    static float yaw(final Direction to) {
        return (360 - to.toYRot()) % 360;
    }

    private static AABB column(final double half, final double from, final double to) {
        return new AABB(-half, from, -half, half, to, half);
    }

    /** @param whole whether the shaft is all there is to look at: an empty stand, or a staff no part of which can be read */
    static AABB shaft(final boolean whole) {
        return whole ? column(THIN, TOP, TIP) : column(THIN, GRIP_TOP, SHAFT_TOP);
    }

    static AABB head() {
        return column(2 * THIN, SHAFT_TOP, TIP);
    }

    static AABB grip() {
        return column(THIN, RING_TOP, GRIP_TOP);
    }

    static AABB ring() {
        return column(RING, TOP, RING_TOP);
    }

    /** On one corner of the block, over the ring, whichever way the staff is turned. */
    static AABB remains() {
        return AABB.ofSize(new Vec3(0.33, RING_TOP + 0.06, 0.33), 0.3, 0.1, 0.3);
    }

    static Vec3 staff() {
        return new Vec3(0, TOP + HALF, 0);
    }

    static Vec3 gem(final Direction side) {
        return new Vec3(side.getStepX() * GEM_OUT, GEM_UP, side.getStepZ() * GEM_OUT);
    }

    static AABB socket(final Direction side) {
        return AABB.ofSize(gem(side), 0.26, 0.32, 0.26);
    }

    /** Over the staff's tip, for the mark on a staff that another is compared with. */
    static Vec3 above() {
        return new Vec3(0, TIP + 0.25, 0);
    }
}
