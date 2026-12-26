package dev.acemagex.effluvia.client;

import dev.acemagex.effluvia.cloud.CloudFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * How strongly gas tints the view, frame by frame. A cloud has no faces inside, so the tint stands in for them. As the eye
 * goes through a face that fills the view, that face is gone from one frame to the next: the tint takes over exactly what it
 * covered, and gives it back on the way out. Every other change comes slowly. Knows nothing of drawing.
 */
final class GasView {

    /** What one layer tints, as a share of what eight do. */
    static final double THINNEST = 0.3;
    /** In this time a change comes about two thirds of the way. */
    static final double EASE_SECONDS = 0.15;
    /** A longer way in one frame is no walk: the tint is there at once. */
    private static final double LEAP = 2.0;

    /**
     * The cloud cell the eye is in.
     *
     * @param within true if the eye is in the layers themselves, false if it is in the empty rest of the cell
     * @param face   how much of what lies behind it one face of the cloud covers, 0 to 1
     */
    record Here(Object gas, BlockPos cell, boolean rising, int layers, boolean within, double face) {

        double target() {
            return face * (THINNEST + (1 - THINNEST) * layers / CloudFaces.FULL);
        }

        /** True if a face of this cloud lies between the eye in it and the eye in {@code other}. */
        private boolean facesTo(@Nullable final Here other) {
            if (!within) {
                return false;
            }
            if (other == null || other.gas != gas) {
                return true;
            }
            if (other.cell.equals(cell)) {
                return !other.within;
            }
            final BlockPos way = other.cell.subtract(cell);
            return !CloudFaces.covered(rising, layers, other.layers, Direction.getNearest(way.getX(), way.getY(), way.getZ()));
        }
    }

    @Nullable
    private Here before;
    @Nullable
    private Vec3 eye;
    private double strength;

    /** How much of the view the tint covers, 0 to 1. */
    double strength() {
        return strength;
    }

    /** The share of the way to its aim that anything easing goes in this time. */
    static double eased(final double seconds) {
        return 1 - Math.exp(-seconds / EASE_SECONDS);
    }

    /** Forgets where the eye was, as for another world. */
    void reset() {
        before = null;
        eye = null;
        strength = 0;
    }

    /** One frame: where the eye is now, which way it looks (length 1), and the time since the last frame. */
    void step(@Nullable final Here here, final Vec3 at, final Vec3 look, final double seconds) {
        final double target = here == null ? 0 : here.target();
        final Vec3 way = eye == null ? null : at.subtract(eye);
        if (way == null || way.lengthSqr() > LEAP * LEAP) {
            strength = target;
        } else {
            // 1: the eye goes where it looks, so a face it goes through was before it. -1: it backs away, and the face stays
            final double ahead = way.normalize().dot(look);
            if (here != null && here.facesTo(before)) {
                strength = 1 - (1 - strength) * (1 - here.face * Math.max(0, ahead));
            }
            if (before != null && before.facesTo(here)) {
                strength = Math.max(0, 1 - (1 - strength) / Math.max(0.01, 1 - before.face * Math.max(0, -ahead)));
            }
            strength += (target - strength) * eased(seconds);
        }
        before = here;
        eye = at;
    }
}
