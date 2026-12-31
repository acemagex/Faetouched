package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;

/**
 * Keeps the faces written to it, four corners each, and hands them on from the farthest to the nearest (0.33.0). A see-through
 * face hides what is drawn after it and behind it, so the order must be right. The game sorts such faces itself, but reads
 * each corner's place in whole steps of four bytes ({@code MeshData.unpackQuadCentroids}), and under a shader pack Iris 1.8.14
 * makes a corner 54 bytes long: from the second face on the places are wrong, and the order is left to chance. Plain, tested
 * without a game. Client thread only. Internal.
 */
final class FaceSort implements VertexConsumer {

    private static final int FLOATS = 8;   // x y z, u v, the normal
    private static final int INTS = 4;     // argb, overlay, light u and v

    private float[] floats = new float[FLOATS * 1024];
    private int[] ints = new int[INTS * 1024];
    /** The corners begun. */
    private int corners;

    /** Before a new thing is written: a face that the last one left unfinished, since it threw, is dropped. */
    FaceSort begin() {
        corners -= corners % 4;
        return this;
    }

    boolean isEmpty() {
        return corners < 4;
    }

    /** Writes all faces to {@code to}, the farthest from the origin (the camera) first, and is empty again. */
    void drawTo(final VertexConsumer to) {
        final long[] order = new long[begin().corners / 4];
        // the bits of a float that isn't negative rise with it: turned round, the farthest comes first, then the one written first
        for (int face = 0; face < order.length; face++) order[face] = (long) ~Float.floatToIntBits(far(face)) << 32 | face;
        Arrays.sort(order);
        for (final long o : order) {
            final int first = (int) o * 4;
            for (int c = first; c < first + 4; c++) {
                final int f = c * FLOATS;
                final int i = c * INTS;
                final int argb = ints[i];
                to.addVertex(floats[f], floats[f + 1], floats[f + 2]).setColor(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, argb >>> 24)
                        .setUv(floats[f + 3], floats[f + 4]).setUv1(ints[i + 1] & 0xFFFF, ints[i + 1] >>> 16).setUv2(ints[i + 2], ints[i + 3])
                        .setNormal(floats[f + 5], floats[f + 6], floats[f + 7]);
            }
        }
        corners = 0;
    }

    /** How far a face's middle is, squared: halfway between two opposite corners, as the game has it. */
    private float far(final int face) {
        final int a = face * 4 * FLOATS;
        final int b = a + 2 * FLOATS;
        float sum = 0;
        for (int i = 0; i < 3; i++) {
            final float middle = (floats[a + i] + floats[b + i]) / 2;
            sum += middle * middle;
        }
        return sum;
    }

    private void set(final int at, final float value) {
        floats[(corners - 1) * FLOATS + at] = value;
    }

    private void set(final int at, final int value) {
        ints[(corners - 1) * INTS + at] = value;
    }

    @Override
    public VertexConsumer addVertex(final float x, final float y, final float z) {
        if (++corners * FLOATS > floats.length) {
            floats = Arrays.copyOf(floats, floats.length * 2);
            ints = Arrays.copyOf(ints, ints.length * 2);
        }
        set(0, x);
        set(1, y);
        set(2, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
        set(0, a << 24 | r << 16 | g << 8 | b);
        return this;
    }

    @Override
    public VertexConsumer setUv(final float u, final float v) {
        set(3, u);
        set(4, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(final int u, final int v) {
        set(1, u | v << 16);
        return this;
    }

    @Override
    public VertexConsumer setUv2(final int u, final int v) {
        set(2, u);
        set(3, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(final float x, final float y, final float z) {
        set(5, x);
        set(6, y);
        set(7, z);
        return this;
    }
}
