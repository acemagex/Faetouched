package dev.acemagex.dwindle.rules;

import java.util.Arrays;

/**
 * Which faces of a thing are seen from far away, from one direction: a small picture of it is drawn, and a face that wins no point of it is
 * hidden. Knows nothing of the game.
 */
public final class Sight {

    /** Numbers to a face: its four corners, in order round it, against the clock for whoever looks at it from before. */
    public static final int FACE = 12;

    /** Points to an edge of the picture, which shows two blocks: three times as fine as the largest slot of a bag. */
    private static final int WIDE = 192;
    private static final float POINTS = WIDE / 2f;
    /** So far behind another a face still lies in the same plane. */
    private static final float LEVEL = 2e-5f;
    private static final float FLAT = 1e-6f;

    private final float[] near = new float[WIDE * WIDE];
    /** To the right, up, and to whoever looks. */
    private final float[][] to;

    private Sight(final float x, final float y, final float z) {
        final float[] back = unit(x, y, z);
        final float[] right = Math.abs(back[1]) < 0.9f ? unit(back[2], 0, -back[0]) : unit(0, -back[2], back[1]);
        to = new float[][] {right, {back[1] * right[2] - back[2] * right[1], back[2] * right[0] - back[0] * right[2], back[0] * right[1] - back[1] * right[0]}, back};
        Arrays.fill(near, Float.NEGATIVE_INFINITY);
    }

    /**
     * @param corners {@link #FACE} numbers for each face, in a block that reaches from 0 to 1
     * @param covers  whether a face hides what is behind it: one with holes or of glass doesn't
     * @param x       the way from the block to whoever looks at it
     */
    public static boolean[] seen(final float[] corners, final boolean[] covers, final float x, final float y, final float z) {
        final Sight sight = new Sight(x, y, z);
        final boolean[] seen = new boolean[covers.length];
        for (int i = 0; i < seen.length; i++) if (covers[i]) sight.face(corners, i, true, false);
        for (int i = 0; i < seen.length; i++) seen[i] = sight.face(corners, i, false, false);
        return seen;
    }

    private static float[] unit(final float x, final float y, final float z) {
        final float length = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[] {x / length, y / length, z / length};
    }

    private float along(final int axis, final float[] corners, final int at) {
        final float[] a = to[axis];
        return (corners[at] - 0.5f) * a[0] + (corners[at + 1] - 0.5f) * a[1] + (corners[at + 2] - 0.5f) * a[2];
    }

    /**
     * Draws a face into the picture, or asks whether any of it is seen there.
     *
     * @param wider half a point larger all round: for one so thin that it lies between the points
     */
    private boolean face(final float[] corners, final int nth, final boolean draws, final boolean wider) {
        final float[] x = new float[4];
        final float[] y = new float[4];
        final float[] z = new float[4];
        for (int c = 0; c < 4; c++) {
            x[c] = along(0, corners, nth * FACE + c * 3) * POINTS + POINTS;
            y[c] = along(1, corners, nth * FACE + c * 3) * POINTS + POINTS;
            z[c] = along(2, corners, nth * FACE + c * 3);
        }
        if ((x[2] - x[0]) * (y[3] - y[1]) - (y[2] - y[0]) * (x[3] - x[1]) <= FLAT) return false; // turned away, or seen from its edge
        final float ux = x[1] - x[0];
        final float uy = y[1] - y[0];
        final float vx = x[3] - x[0];
        final float vy = y[3] - y[0];
        final float area = ux * vy - uy * vx;
        final boolean odd = area <= FLAT || Math.abs(x[2] - x[1] - vx) + Math.abs(y[2] - y[1] - vy) > 0.1f;
        final int fromX = (int) Math.floor(min(x)) - 1;
        final int toX = (int) Math.ceil(max(x)) + 1;
        final int fromY = (int) Math.floor(min(y)) - 1;
        final int toY = (int) Math.ceil(max(y)) + 1;
        if (odd || fromX < 0 || fromY < 0 || toX >= WIDE || toY >= WIDE) return true; // no such picture can be drawn: it is seen
        final float moreU = wider ? (Math.abs(vx) + Math.abs(vy)) / (2 * area) : 0;
        final float moreV = wider ? (Math.abs(ux) + Math.abs(uy)) / (2 * area) : 0;
        final float level = wider ? 1 / POINTS : LEVEL;
        boolean any = false;
        for (int py = fromY; py <= toY; py++) {
            for (int px = fromX; px <= toX; px++) {
                final float dx = px + 0.5f - x[0];
                final float dy = py + 0.5f - y[0];
                final float u = (dx * vy - dy * vx) / area;
                final float v = (dy * ux - dx * uy) / area;
                if (u < -moreU || u > 1 + moreU || v < -moreV || v > 1 + moreV) continue;
                any = true;
                final float depth = z[0] + Math.clamp(u, 0f, 1f) * (z[1] - z[0]) + Math.clamp(v, 0f, 1f) * (z[3] - z[0]);
                final int i = py * WIDE + px;
                if (draws) near[i] = Math.max(near[i], depth);
                else if (depth >= near[i] - level) return true;
            }
        }
        return !any && !draws && !wider && face(corners, nth, false, true);
    }

    private static float min(final float[] of) {
        return Math.min(Math.min(of[0], of[1]), Math.min(of[2], of[3]));
    }

    private static float max(final float[] of) {
        return Math.max(Math.max(of[0], of[1]), Math.max(of[2], of[3]));
    }
}
