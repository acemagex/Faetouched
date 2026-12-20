package dev.acemagex.heddle.client;

import java.util.ArrayList;
import java.util.List;

/**
 * A block outline's lines (0.12.0), with no game: the 12 edges of the unit cube grown by {@link #MARGIN} on every side,
 * each as {x0, y0, z0, x1, y1, z1} from the block's corner. Pure, so a plain test can count and place them.
 */
final class OutlineGeometry {

    /** How far outside the cube the edges sit, so a depth-tested outline never fights the block's faces. */
    static final float MARGIN = 0.002F;

    private OutlineGeometry() {
    }

    /** The 12 edges, each a pair of corners differing along one axis only. */
    static List<float[]> edges() {
        final float lo = -MARGIN;
        final float hi = 1 + MARGIN;
        final float[] v = {lo, hi};
        final List<float[]> out = new ArrayList<>(12);
        for (final float a : v) {
            for (final float b : v) {
                out.add(new float[] {lo, a, b, hi, a, b}); // along x
                out.add(new float[] {a, lo, b, a, hi, b}); // along y
                out.add(new float[] {a, b, lo, a, b, hi}); // along z
            }
        }
        return out;
    }
}
