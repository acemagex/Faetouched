package dev.acemagex.heddle.client;

import java.util.Arrays;

/**
 * Meshes a body of cells (0.13.0, suite/heddle/docs/scenes-cell-bodies.md; the second drawing trial's mesher, B-145): one quad
 * per open cell face, packed into ints, no merging. Faces of a grid meet edge to edge at the same corners, so no cracks
 * open between them (merging would make T-junctions). Pure Java, so a plain test counts what it makes.
 *
 * <p>Two shells: {@code surface}, every solid cell's faces open to empty space or the body's outside (what the solid
 * body shows), each flagged when its cell is the guide's ({@link #FLAG_GUIDE}) or the guide lies in the column going in
 * from it ({@link #FLAG_BEHIND}, what {@code tint} warms); and {@code guide}, the guide's skin: a guide cell still solid,
 * its faces open to anything that is not a solid guide cell (the x-ray layer). The trial's third shell (the wood
 * alone, for a translucent body) is not built: the author chose x-ray (answer 90).
 */
final class CellMesher {

    static final int FLAG_GUIDE = 1;
    static final int FLAG_BEHIND = 2;

    /** The six faces in {@code Direction}'s 3D data order: down, up, north (-z), south (+z), west (-x), east (+x). */
    static final int[][] DIRS = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** What a mesh reads: a box of cells, which are solid, and which are the guide's. */
    interface Cells {
        int nx();

        int ny();

        int nz();

        boolean solid(int x, int y, int z);

        boolean guide(int x, int y, int z);
    }

    /** A face packed: x (bits 0-6), y (7-13), z (14-20), direction (21-23), flags (24-25). Cells up to 128 a side. */
    static int pack(final int x, final int y, final int z, final int dir, final int flags) {
        return x | y << 7 | z << 14 | dir << 21 | flags << 24;
    }

    static int x(final int f) {
        return f & 127;
    }

    static int y(final int f) {
        return f >>> 7 & 127;
    }

    static int z(final int f) {
        return f >>> 14 & 127;
    }

    static int dir(final int f) {
        return f >>> 21 & 7;
    }

    static int flags(final int f) {
        return f >>> 24 & 3;
    }

    /** One mesh: the two shells, and how long it took. */
    record Mesh(int[] surface, int[] guide, long nanos) { }

    private CellMesher() {
    }

    static Mesh mesh(final Cells g) {
        final long t0 = System.nanoTime();
        final IntList surface = new IntList();
        final IntList guide = new IntList();
        final int nx = g.nx();
        final int ny = g.ny();
        final int nz = g.nz();
        for (int y = 0; y < ny; y++) {
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    if (!g.solid(x, y, z)) continue;
                    final boolean isGuide = g.guide(x, y, z);
                    for (int d = 0; d < 6; d++) {
                        final int[] o = DIRS[d];
                        final int ax = x + o[0];
                        final int ay = y + o[1];
                        final int az = z + o[2];
                        if (!g.solid(ax, ay, az)) {
                            int flags = isGuide ? FLAG_GUIDE : 0;
                            if (!isGuide && guideBehind(g, x, y, z, o)) flags |= FLAG_BEHIND;
                            surface.add(pack(x, y, z, d, flags));
                        }
                        if (isGuide && !(g.guide(ax, ay, az) && g.solid(ax, ay, az))) guide.add(pack(x, y, z, d, FLAG_GUIDE));
                    }
                }
            }
        }
        return new Mesh(surface.toArray(), guide.toArray(), System.nanoTime() - t0);
    }

    /** Whether a guide cell lies in the column going in from a face (from the cell itself to the grid's far side). */
    private static boolean guideBehind(final Cells g, final int x, final int y, final int z, final int[] out) {
        int cx = x;
        int cy = y;
        int cz = z;
        while (cx >= 0 && cy >= 0 && cz >= 0 && cx < g.nx() && cy < g.ny() && cz < g.nz()) {
            if (g.guide(cx, cy, cz)) return true;
            cx -= out[0];
            cy -= out[1];
            cz -= out[2];
        }
        return false;
    }

    /**
     * A cell face's four corners in cell units: on the face's plane, from its low corner along two edges t1 and t2
     * chosen so t1 x t2 is the outward normal, so the winding is counter-clockwise seen from outside (the trial's).
     */
    static float[][] corners(final int face) {
        final int[] n = DIRS[dir(face)];
        final int axis = n[0] != 0 ? 0 : n[1] != 0 ? 1 : 2;
        // t1, t2 with t1 x t2 = +axis: x -> (y, z), y -> (z, x), z -> (x, y)
        int a1 = (axis + 1) % 3;
        int a2 = (axis + 2) % 3;
        if (n[axis] < 0) {
            final int t = a1;
            a1 = a2;
            a2 = t;
        }
        final float[] p = {x(face), y(face), z(face)};
        if (n[axis] > 0) p[axis] += 1;
        final float[] p1 = p.clone();
        p1[a1] += 1;
        final float[] p2 = p1.clone();
        p2[a2] += 1;
        final float[] p3 = p.clone();
        p3[a2] += 1;
        return new float[][] {p, p1, p2, p3};
    }

    /** A growable int array, to keep the mesher free of boxing. */
    static final class IntList {
        private int[] a = new int[1024];
        private int n;

        void add(final int v) {
            if (n == a.length) a = Arrays.copyOf(a, n * 2);
            a[n++] = v;
        }

        int[] toArray() {
            return Arrays.copyOf(a, n);
        }
    }
}
