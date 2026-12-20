package dev.acemagex.heddle.client;

import net.minecraft.core.Direction;

/** Where a cue's quad sits on each face of a block: no render classes, so plain tests can load it. Internal. */
final class CueGeometry {

    /** How far a cue's quad sits off its face, in blocks: enough to stay out of the face's own depth. */
    static final float LIFT = 0.002F;

    private CueGeometry() {
    }

    /** The four corners of a face of the unit block, in order, lifted LIFT outward. */
    static float[][] corners(final Direction face) {
        final float lo = -LIFT;
        final float hi = 1 + LIFT;
        return switch (face) {
            case DOWN -> new float[][] {{0, lo, 0}, {1, lo, 0}, {1, lo, 1}, {0, lo, 1}};
            case UP -> new float[][] {{0, hi, 0}, {0, hi, 1}, {1, hi, 1}, {1, hi, 0}};
            case NORTH -> new float[][] {{0, 0, lo}, {0, 1, lo}, {1, 1, lo}, {1, 0, lo}};
            case SOUTH -> new float[][] {{0, 0, hi}, {1, 0, hi}, {1, 1, hi}, {0, 1, hi}};
            case WEST -> new float[][] {{lo, 0, 0}, {lo, 0, 1}, {lo, 1, 1}, {lo, 1, 0}};
            case EAST -> new float[][] {{hi, 0, 0}, {hi, 1, 0}, {hi, 1, 1}, {hi, 0, 1}};
        };
    }
}
