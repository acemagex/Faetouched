package net.faetouched.spike.client;

import java.util.List;
import java.util.Random;

/**
 * B-145's bench for the second trial's pure parts (prototypes/stint/trial-2.md): checks the cell ray, the chip, the
 * mesher and the trace judge, and times the re-mesh. Compiled with the spike's own four pure classes by run.js, with a
 * plain JDK and no Minecraft. Exit 0 when every check passes, 1 when one fails.
 */
public final class CellBench {

    private static int failures;

    private static void check(final boolean ok, final String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }

    public static void main(final String[] args) {
        System.out.println("The cell ray");
        final CellGrid g = new CellGrid(16, 1, 1, 1);
        // from the front (+z side), straight in at cell (3, 4): hits cell z 15 by its +z face (index 4)
        CellRay.Hit h = CellRay.cast(g, 3.5, 4.5, 30, 3.5, 4.5, -10);
        check(h != null && h.x() == 3 && h.y() == 4 && h.z() == 15 && h.dir() == 4, "straight in from +z hits (3, 4, 15) by its +z face: " + h);
        // from above, straight down: the top layer by its +y face (index 2)
        h = CellRay.cast(g, 8.5, 40, 8.5, 8.5, -5, 8.5);
        check(h != null && h.y() == 15 && h.dir() == 2, "straight down hits y 15 by its +y face: " + h);
        // a ray that misses the box
        check(CellRay.cast(g, 20, 20, 20, 40, 40, 40) == null, "a ray beside the box misses");
        // dig the front cell out: the ray goes one deeper and enters by +z again
        g.remove(List.of(new int[] {3, 4, 15}));
        h = CellRay.cast(g, 3.5, 4.5, 30, 3.5, 4.5, -10);
        check(h != null && h.z() == 14 && h.dir() == 4, "with (3, 4, 15) gone the ray reaches z 14: " + h);
        // diagonal from -x, -y, -z: enters by one of the minus faces
        h = CellRay.cast(g, -5, -4, -3, 20, 20, 20);
        check(h != null && (h.dir() == 1 || h.dir() == 3 || h.dir() == 5), "a diagonal from below the low corner enters by a minus face: " + h);
        // starting inside the box, in an empty cell
        h = CellRay.cast(g, 3.5, 4.5, 15.5, 3.5, 4.5, -10);
        check(h != null && h.z() == 14, "a ray starting inside an empty cell hits the next solid one: " + h);

        System.out.println("The chip");
        final CellGrid c = new CellGrid(16, 1, 1, 1);
        CellGrid.Chip chip = c.chip(1, 1, 15, 4, 1, 0.5, 0.5);
        check(chip.take().size() == 1 && chip.refused().isEmpty(), "1x1 at a corner of the front takes 1");
        chip = c.chip(1, 1, 15, 4, 3, 0.5, 0.5);
        check(chip.take().size() == 9, "3x3 at (1, 1) on the front takes 9");
        chip = c.chip(0, 0, 15, 4, 3, 0.5, 0.5);
        check(chip.take().size() == 4, "3x3 at the corner (0, 0) takes the 4 inside the body");
        chip = c.chip(5, 5, 15, 4, 2, 0.8, 0.8);
        check(chip.take().size() == 4 && contains(chip.take(), 6, 6, 15), "2x2 leaning to the high side takes (6, 6)");
        chip = c.chip(5, 5, 15, 4, 2, 0.2, 0.2);
        check(chip.take().size() == 4 && contains(chip.take(), 4, 4, 15), "2x2 leaning to the low side takes (4, 4)");
        // the guide: the staff's shaft is the 2x2 column at x, z 7 and 8; dig down to it from the top at (7, 15, 7)
        final CellGrid s = new CellGrid(16, 1, 1, 1);
        check(s.guide(7, 8, 7) && s.guide(8, 8, 8) && !s.guide(6, 8, 7), "the shaft is cells 7 and 8 across");
        for (final int[] shape : new int[][] {{16, 1}, {16, 2}, {32, 1}, {32, 2}}) {
            final CellGrid rg = new CellGrid(shape[0], 1, shape[1], 1);
            final int ringRow = rowGuide(rg, (int) (0.33 * rg.ny));   // the row the ring sits on, a third of the way up
            final int shaftRow = rowGuide(rg, rg.ny / 2);
            check(ringRow > shaftRow && shaftRow > 0, "at " + shape[0] + " cells and " + shape[1] + " block(s) high the ring's row is wider than the shaft ("
                    + ringRow + " against " + shaftRow + ")");
        }
        // open the front down to the shaft: remove z 15 .. 9 at x 7, y 8
        for (int z = 15; z >= 9; z--) s.remove(List.of(new int[] {7, 8, z}));
        chip = s.chip(7, 8, 8, 4, 1, 0.5, 0.5);
        check(chip.take().isEmpty() && chip.refused().size() == 1, "a chip on the shaft is refused");
        chip = s.chip(7, 8, 8, 4, 3, 0.5, 0.5);
        check(chip.refused().size() == 1 && chip.take().isEmpty(), "a 3x3 there takes only open cells: the shaft refused, the covered rest left");
        check(s.woodTouchingGuide() > 0, "the staff is not free yet: " + s.woodTouchingGuide());
        final CellGrid free = new CellGrid(16, 1, 1, 1);
        clearAllWood(free);
        check(free.woodTouchingGuide() == 0, "with all wood gone the staff is free");

        System.out.println("The mesher");
        final CellGrid whole = new CellGrid(16, 1, 1, 1);
        CellMesher.Mesh m = CellMesher.mesh(whole);
        check(m.surface().length == 6 * 16 * 16, "a whole block shows 6 x 256 faces: " + m.surface().length);
        int guideFaces = 0;
        int behind = 0;
        for (final int f : m.surface()) {
            if ((CellMesher.flags(f) & CellMesher.FLAG_GUIDE) != 0) guideFaces++;
            if ((CellMesher.flags(f) & CellMesher.FLAG_BEHIND) != 0) behind++;
        }
        check(guideFaces == 0, "no guide face on a whole block's surface");
        for (final int[] shape : new int[][] {{16, 2}, {32, 1}, {32, 2}}) {
            final CellGrid gg = new CellGrid(shape[0], 1, shape[1], 1);
            int open = 0;
            for (final int f : CellMesher.mesh(gg).surface()) if ((CellMesher.flags(f) & CellMesher.FLAG_GUIDE) != 0) open++;
            check(open == 0 && gg.guideCount() > 0, "at " + shape[0] + " cells and " + shape[1] + " block(s) high the guide (" + gg.guideCount() + " cells) is inside the wood");
        }
        check(behind > 0, "the guide's silhouette lies behind some faces: " + behind);
        check(m.guide().length > 0 && m.edges().length > 0, "the staff has a skin (" + m.guide().length + ") and outline edges (" + m.edges().length / 6 + ")");
        final CellMesher.Mesh mf = CellMesher.mesh(free);
        check(mf.wood().length == 0 && mf.surface().length == mf.guide().length, "with the wood gone, the surface is the staff's skin");
        // packing round trip
        final int p = CellMesher.pack(127, 64, 3, 5, 3);
        check(CellMesher.x(p) == 127 && CellMesher.y(p) == 64 && CellMesher.z(p) == 3 && CellMesher.dir(p) == 5 && CellMesher.flags(p) == 3, "a packed face reads back");

        System.out.println("The trace judge");
        final TraceJudge j = new TraceJudge(TraceJudge.ZIGZAG, 1, 2, 0.06);
        check(j.add(0.2, 0.24) != null && j.samples().get(0).on(), "a point on the path is on");
        check(!j.add(0.6, 0.24).on(), "a point 0.4 across is off");
        j.clear();
        final double[][] path = j.path;
        for (int i = 0; i + 1 < path.length; i++) {
            for (int k = 0; k <= 40; k++) {
                final double t = k / 40.0;
                j.add(path[i][0] + (path[i + 1][0] - path[i][0]) * t + 0.02, path[i][1] + (path[i + 1][1] - path[i][1]) * t);
            }
        }
        check(j.coverage() > 0.99 && j.onShare() == 1.0, String.format("following the path 0.02 off covers %.3f, %.3f on", j.coverage(), j.onShare()));

        System.out.println("Re-mesh time (nanoTime, best and worst of 200 runs after 200 warm-up runs)");
        time("1x1x1 block at 16, whole", new CellGrid(16, 1, 1, 1));
        time("1x1x2 log at 16, whole", new CellGrid(16, 1, 2, 1));
        final CellGrid chipped = new CellGrid(16, 1, 2, 1);
        final Random r = new Random(145);
        for (int i = 0; i < 3000; i++) {
            final int x = r.nextInt(chipped.nx);
            final int y = r.nextInt(chipped.ny);
            final int z = r.nextInt(chipped.nz);
            if (!chipped.guide(x, y, z)) chipped.remove(List.of(new int[] {x, y, z}));
        }
        time("1x1x2 log at 16, 3,000 random cells gone", chipped);
        final CellGrid checker = new CellGrid(16, 1, 2, 1);
        for (int y = 0; y < checker.ny; y++) {
            for (int z = 0; z < checker.nz; z++) {
                for (int x = 0; x < checker.nx; x++) {
                    if ((x + y + z) % 2 == 1 && !checker.guide(x, y, z)) checker.remove(List.of(new int[] {x, y, z}));
                }
            }
        }
        time("1x1x2 log at 16, checkerboard (the worst surface)", checker);
        time("1x1x2 log at 32, whole", new CellGrid(32, 1, 2, 1));

        System.out.println(failures == 0 ? "ALL CHECKS PASS" : failures + " CHECK(S) FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    private static boolean contains(final List<int[]> cells, final int x, final int y, final int z) {
        for (final int[] c : cells) if (c[0] == x && c[1] == y && c[2] == z) return true;
        return false;
    }

    private static int rowGuide(final CellGrid g, final int y) {
        int n = 0;
        for (int z = 0; z < g.nz; z++) for (int x = 0; x < g.nx; x++) if (g.guide(x, y, z)) n++;
        return n;
    }

    private static void clearAllWood(final CellGrid g) {
        for (int y = 0; y < g.ny; y++) {
            for (int z = 0; z < g.nz; z++) {
                for (int x = 0; x < g.nx; x++) {
                    if (g.wood(x, y, z)) g.remove(List.of(new int[] {x, y, z}));
                }
            }
        }
    }

    private static void time(final String what, final CellGrid g) {
        for (int i = 0; i < 200; i++) CellMesher.mesh(g);
        long best = Long.MAX_VALUE;
        long worst = 0;
        int faces = 0;
        for (int i = 0; i < 200; i++) {
            final CellMesher.Mesh m = CellMesher.mesh(g);
            best = Math.min(best, m.nanos());
            worst = Math.max(worst, m.nanos());
            faces = m.surface().length;
        }
        System.out.printf("  %-52s %6d faces, best %.3f ms, worst %.3f ms%n", what, faces, best / 1e6, worst / 1e6);
    }
}
