package dev.acemagex.effluvia.cloud;

import net.minecraft.core.Direction;

/** Which faces of a cloud are never seen because the same gas lies against them. */
public final class CloudFaces {

    public static final int FULL = 8;

    private CloudFaces() {
    }

    /**
     * True if the face of a cloud of {@code own} layers toward {@code side} is covered by {@code other} layers of the same
     * gas there. A side face is covered by a neighbour at least as thick. Of two cells on top of each other, the one the gas
     * rests against (the ceiling of a rising gas, the floor of a sinking one) is touched only by a full neighbour, and the
     * open face is touched only when this cell is full.
     */
    public static boolean covered(final boolean rising, final int own, final int other, final Direction side) {
        if (side.getAxis().isHorizontal()) {
            return other >= own;
        }
        final boolean resting = (side == Direction.UP) == rising;
        return resting ? other == FULL : own == FULL;
    }
}
