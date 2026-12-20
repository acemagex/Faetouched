package dev.acemagex.lode;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.lode.gen.OreParams;
import dev.acemagex.lode.gen.VeinPlanner;
import dev.acemagex.lode.gen.VeinPlanner.Vein;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The planner's rules (sketch section 11). Each rule is judged by the test's own {@link Judge}, written apart from the
 * planner's code, on what the **growth alone** gives ({@link VeinPlanner#growAt}, without the final check
 * {@link VeinPlanner#plan} adds), so a fault in the growth is not hidden by the check behind it; and each has a control
 * that runs the same path with the rule switched off or loosened and must be caught. Every {@code plan} call must also
 * report no recheck failure: the final check refusing a grown vein means the growth broke a rule.
 */
class PlannerTest {

    private final VeinPlanner.Counters counters = new VeinPlanner.Counters();

    @AfterEach
    void growthNeverNeededTheFinalCheck() {
        assertEquals(0, counters.recheckFailures, "veins the growth gave that the final check then refused");
    }

    static OreParams ore(final int min, final int typical, final int max, final int cover, final int spacing, final boolean stringy) {
        return new OreParams(1, 1, min, typical, max, 4, 59, false, spacing, cover, stringy, 20, spacing);
    }

    static final OreParams TIN = ore(8, 28, 48, 1, 2, false);

    Vein plan(final Grid g, final OreParams o, final long seed) {
        // Xoroshiro, as the generator uses: the legacy source's first draws from consecutive seeds are correlated.
        return VeinPlanner.plan(g, o, new XoroshiroRandomSource(seed), counters);
    }

    /**
     * The growth alone, from spots the test draws itself (in the ore's margin square and height range), up to 20 spots:
     * the first vein grown, with no final check.
     */
    static Vein grow(final Grid g, final OreParams o, final long seed) {
        final Random r = new Random(seed * 7919 + 13);
        final XoroshiroRandomSource random = new XoroshiroRandomSource(seed);
        final int n = VeinPlanner.drawSize(o, random);
        final int m = o.margin();
        for (int t = 0; t < 20; t++) {
            final int x = m + r.nextInt(16 - 2 * m), z = m + r.nextInt(16 - 2 * m);
            final int y = o.heightMin() + r.nextInt(o.heightMax() - o.heightMin() + 1);
            final Vein v = VeinPlanner.growAt(g, o, random, n, x, y, z);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    /** The test's own judge of a vein in a grid: the rules written again, apart from the planner's code. */
    static final class Judge {
        static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

        static Set<Long> keys(final Vein v) {
            final Set<Long> s = new HashSet<>();
            for (int i = 0; i < v.size(); i++) {
                s.add(Grid.key(v.x(i), v.y(i), v.z(i)));
            }
            return s;
        }

        /** Faces (out to {@code thickness}) that are neither the vein nor stone, obsidian or sandstone. */
        static int openFaces(final Grid g, final Vein v, final int thickness) {
            final Set<Long> in = keys(v);
            int open = 0;
            for (int i = 0; i < v.size(); i++) {
                for (final int[] f : FACES) {
                    for (int k = 1; k <= thickness; k++) {
                        final int x = v.x(i) + f[0] * k, y = v.y(i) + f[1] * k, z = v.z(i) + f[2] * k;
                        if (x < 0 || x > 15 || z < 0 || z > 15 || y < g.minY || y >= g.minY + g.height) {
                            open++;
                            continue;
                        }
                        final byte kind = g.get(x, y, z);
                        final boolean solid = kind == Grid.STONE || kind == Grid.OBSIDIAN || kind == Grid.SANDSTONE;
                        if (!in.contains(Grid.key(x, y, z)) && (!solid || g.veins.containsKey(Grid.key(x, y, z)))) {
                            open++;
                        }
                    }
                }
            }
            return open;
        }

        static boolean onePiece(final Vein v) {
            final Set<Long> in = keys(v);
            final Set<Long> seen = new HashSet<>();
            final List<int[]> stack = new ArrayList<>();
            stack.add(new int[]{v.x(0), v.y(0), v.z(0)});
            seen.add(Grid.key(v.x(0), v.y(0), v.z(0)));
            while (!stack.isEmpty()) {
                final int[] p = stack.remove(stack.size() - 1);
                for (final int[] f : FACES) {
                    final long k = Grid.key(p[0] + f[0], p[1] + f[1], p[2] + f[2]);
                    if (in.contains(k) && seen.add(k)) {
                        stack.add(new int[]{p[0] + f[0], p[1] + f[1], p[2] + f[2]});
                    }
                }
            }
            return seen.size() == in.size() && in.size() == v.size();
        }

        /** The least distance (largest axis gap) between blocks of two veins, given their world x offsets. */
        static int gap(final Vein a, final int ax, final Vein b, final int bx) {
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < a.size(); i++) {
                for (int j = 0; j < b.size(); j++) {
                    final int d = Math.max(Math.abs(a.x(i) + ax - b.x(j) - bx), Math.max(Math.abs(a.y(i) - b.y(j)), Math.abs(a.z(i) - b.z(j))));
                    best = Math.min(best, d);
                }
            }
            return best;
        }

        /** The least gap between any two veins of the lists (within one list too, when {@code same}). */
        static int leastGap(final List<Vein> a, final List<Vein> b, final int bx, final boolean same) {
            int best = Integer.MAX_VALUE;
            for (int i = 0; i < a.size(); i++) {
                for (int j = same ? i + 1 : 0; j < b.size(); j++) {
                    best = Math.min(best, gap(a.get(i), 0, b.get(j), bx));
                }
            }
            return best;
        }
    }

    @Test
    void sizesStayInRangeAndFollowTheTriangle() {
        // A lopsided triangle (8, 12, 48): its mean, 22.7, is far from a uniform draw's (28) and from the peak (12), so a
        // size draw that ignored the triangle could not pass.
        final OreParams lopsided = ore(8, 12, 48, 1, 2, false);
        double sum = 0;
        for (long seed = 0; seed < 2000; seed++) {
            final Vein v = plan(new Grid(0, 64, Grid.STONE), lopsided, seed);
            assertNotNull(v, "solid stone always takes a vein (seed " + seed + ")");
            assertTrue(v.size() >= 8 && v.size() <= 48, "size " + v.size());
            assertTrue(Judge.onePiece(v), "one piece (seed " + seed + ")");
            sum += v.size();
        }
        final double mean = sum / 2000, want = (8 + 12 + 48) / 3.0;
        assertTrue(Math.abs(mean - want) < want * 0.05, "mean size " + mean + " against " + want);
    }

    @Test
    void sizeControlAVeinAllowedPast48IsCaught() {
        // Control: the same path with the most raised to 64 (peak 60) must give veins the 8-to-48 rule catches.
        int over = 0;
        for (long seed = 0; seed < 200; seed++) {
            final Vein v = plan(new Grid(0, 64, Grid.STONE), ore(8, 60, 64, 1, 2, false), seed);
            if (v != null && v.size() > 48) {
                over++;
            }
        }
        assertTrue(over > 0, "with the most at 64 some vein passes 48");
    }

    @Test
    void grownVeinsInACaveRiddledChunkAreEnclosed() {
        for (final int cover : new int[]{1, 2}) {
            int placed = 0;
            for (long seed = 0; seed < 400; seed++) {
                final Grid g = new Grid(0, 64, Grid.STONE).caves(seed, 60);
                final Vein v = grow(g, ore(8, 20, 40, cover, 2, false), seed);
                if (v == null) {
                    continue;
                }
                placed++;
                assertEquals(0, Judge.openFaces(g, v, cover), "open faces, cover " + cover + ", seed " + seed);
                assertTrue(Judge.onePiece(v));
            }
            assertTrue(placed > 100, "enough veins to judge, cover " + cover + ": " + placed);
        }
    }

    @Test
    void enclosureControlGrowthWithCoverZeroShowsFaces() {
        // Control: the growth with the cover check off (cover 0); the judge, asking for thickness 1, must find open faces.
        int open = 0;
        for (long seed = 0; seed < 400; seed++) {
            final Grid g = new Grid(0, 64, Grid.STONE).caves(seed, 60);
            final Vein v = grow(g, ore(8, 20, 40, 0, 2, false), seed);
            if (v != null) {
                open += Judge.openFaces(g, v, 1);
            }
        }
        assertTrue(open > 0, "with cover 0 some vein must show a face");
    }

    @Test
    void theGrowthGivesAllOrNothing() {
        final OreParams eight = new OreParams(1, 1, 8, 8, 8, 30, 30, false, 2, 1, false, 64, 2);
        // A pocket of 7: the growth from inside it, asked for 8, gives nothing (not its 7).
        assertNull(VeinPlanner.growAt(pocket(7), eight, new XoroshiroRandomSource(1), 8, 4, 30, 8), "a 7-block pocket gives nothing");
        // Control: the same growth in a pocket of 8 gives exactly 8.
        final Vein v = VeinPlanner.growAt(pocket(8), eight, new XoroshiroRandomSource(1), 8, 4, 30, 8);
        assertNotNull(v, "an 8-block pocket gives a vein of 8");
        assertEquals(8, v.size());
        // And plan, trying spots, never lands anything in the 7-block pocket.
        for (long seed = 0; seed < 200; seed++) {
            assertNull(plan(pocket(7), eight, seed), "plan in a 7-block pocket (seed " + seed + ")");
        }
    }

    /** Obsidian everywhere, with a row of {@code n} stone blocks at y 30, z 8, from x 4. */
    static Grid pocket(final int n) {
        final Grid g = new Grid(0, 64, Grid.OBSIDIAN);
        for (int i = 0; i < n; i++) {
            g.set(4 + i % 8, 30 + i / 8, 8, Grid.STONE);
        }
        return g;
    }

    /** Grows up to 40 veins of the ore into one grid, each laid over it as the generator's overlay does. */
    static List<Vein> fill(final Grid g, final OreParams o, final long seed0) {
        final List<Vein> out = new ArrayList<>();
        for (long seed = seed0; seed < seed0 + 40; seed++) {
            final Vein v = grow(g, o, seed);
            if (v != null) {
                g.addVein(v, o.spacing());
                out.add(v);
            }
        }
        return out;
    }

    @Test
    void veinsInOneChunkKeepTheirSpacing() {
        for (final int spacing : new int[]{2, 3, 5}) {
            final List<Vein> veins = fill(new Grid(0, 64, Grid.STONE), ore(8, 12, 20, 1, spacing, false), 0);
            assertTrue(veins.size() >= 4, "several veins to compare, spacing " + spacing + ": " + veins.size());
            assertTrue(Judge.leastGap(veins, veins, 0, true) >= spacing, "spacing " + spacing);
        }
        // Control: veins grown at spacing 2 come closer than 5 somewhere.
        final List<Vein> tight = fill(new Grid(0, 64, Grid.STONE), ore(8, 12, 20, 1, 2, false), 0);
        assertTrue(Judge.leastGap(tight, tight, 0, true) < 5, "veins grown at spacing 2 are not all 5 apart");
    }

    @Test
    void veinsInNeighbouringChunksKeepTheirSpacing() {
        for (final int spacing : new int[]{2, 3, 4, 8}) {
            final OreParams o = ore(8, 12, 20, 1, spacing, false);
            for (long seed = 0; seed < 60; seed++) {
                final Vein a = grow(new Grid(0, 64, Grid.STONE), o, seed);
                final Vein b = grow(new Grid(0, 64, Grid.STONE), o, seed + 1000);
                assertTrue(Judge.gap(a, 0, b, 16) >= spacing, "across the edge, spacing " + spacing);
                final int m = o.margin();
                for (int i = 0; i < a.size(); i++) {
                    assertTrue(a.x(i) >= m && a.x(i) <= 15 - m && a.z(i) >= m && a.z(i) <= 15 - m, "margin " + m);
                }
            }
        }
        // Control: the growth refuses a start on the chunk's side (the margin is what keeps the edge).
        assertNull(VeinPlanner.growAt(new Grid(0, 64, Grid.STONE), TIN, new XoroshiroRandomSource(1), 8, 0, 30, 8));
        // And a pair either side of the edge, as a margin of 0 would allow, is caught as touching.
        final Vein left = new Vein(0, 0, new int[]{(10 << 8) | (5 << 4) | 15});
        final Vein right = new Vein(0, 0, new int[]{(11 << 8) | (6 << 4)});
        assertTrue(Judge.gap(left, 0, right, 16) < 2, "the control pair touches at a corner");
    }

    @Test
    void twoOresKeepTheLargerSpacing() {
        // Ore A keeps 8, ore B 2; both know the widest is 8. Between an A and a B vein, 8 holds; between two B veins, 2.
        // A starts in y 4 to 40, B in y 36 to 90, so they meet near y 36 to 40 and B has room above.
        final OreParams a = new OreParams(1, 1, 8, 10, 12, 4, 40, false, 8, 1, false, 20, 8);
        final OreParams b = new OreParams(1, 1, 8, 10, 12, 36, 90, false, 2, 1, false, 20, 8);
        final Grid g = new Grid(0, 96, Grid.STONE);
        final List<Vein> as = fill(g, a, 0);
        final List<Vein> bs = fill(g, b, 100);
        assertTrue(!as.isEmpty() && bs.size() >= 2, "veins of both: " + as.size() + ", " + bs.size());
        assertTrue(Judge.leastGap(as, bs, 0, false) >= 8, "A to B within a chunk");
        assertTrue(Judge.leastGap(bs, bs, 0, true) >= 2, "B to B");
        // Across the edge, both in the same band, so the side gap is what decides.
        final OreParams aSide = new OreParams(1, 1, 8, 10, 12, 30, 34, false, 8, 1, false, 20, 8);
        final OreParams bSide = new OreParams(1, 1, 8, 10, 12, 30, 34, false, 2, 1, false, 20, 8);
        for (long seed = 0; seed < 60; seed++) {
            final Vein va = grow(new Grid(0, 64, Grid.STONE), aSide, seed);
            final Vein vb = grow(new Grid(0, 64, Grid.STONE), bSide, seed + 500);
            assertTrue(Judge.gap(va, 0, vb, 16) >= 8, "A to B across the edge (seed " + seed + ")");
        }
        // Control: B not told the widest (margin 1, looking only 1 block out) comes closer than 8 to A somewhere.
        final OreParams narrow = new OreParams(1, 1, 8, 10, 12, 36, 90, false, 2, 1, false, 20, 2);
        final OreParams narrowSide = new OreParams(1, 1, 8, 10, 12, 30, 34, false, 2, 1, false, 20, 2);
        final Grid h = new Grid(0, 96, Grid.STONE);
        final List<Vein> as2 = fill(h, a, 0);
        final List<Vein> bs2 = fill(h, narrow, 100);
        // Across: A grown from the far side of its margin (x 11), B from the near side of its own (x 1).
        final Vein farA = VeinPlanner.growAt(new Grid(0, 64, Grid.STONE), aSide, new XoroshiroRandomSource(3), 8, 11, 32, 8);
        final Vein nearB = VeinPlanner.growAt(new Grid(0, 64, Grid.STONE), narrowSide, new XoroshiroRandomSource(4), 8, 1, 32, 8);
        assertNotNull(farA);
        assertNotNull(nearB);
        final int across = Judge.gap(farA, 0, nearB, 16);
        assertTrue(Judge.leastGap(as2, bs2, 0, false) < 8, "without the widest, 8 is broken within a chunk");
        assertTrue(across < 8, "without the widest, 8 is broken across the edge: " + across);
    }

    @Test
    void aVeinStaysOnItsHostLine() {
        int mixed = 0, placed = 0;
        for (long seed = 0; seed < 300; seed++) {
            final Grid g = new Grid(0, 64, Grid.STONE);
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 64; y++) {
                    for (int z = 8; z < 16; z++) {
                        g.set(x, y, z, Grid.SANDSTONE);
                    }
                }
            }
            final Vein v = grow(g, TIN, seed);
            if (v == null) {
                continue;
            }
            placed++;
            final int line = g.hostLine(v.x(0), v.y(0), v.z(0));
            for (int i = 0; i < v.size(); i++) {
                if (g.hostLine(v.x(i), v.y(i), v.z(i)) != line) {
                    mixed++;
                }
            }
        }
        assertTrue(placed > 200);
        assertEquals(0, mixed, "members off the vein's host line");
        // Control: a vein built across the line between stone (z 7) and sandstone (z 8) is caught by the same count.
        final Grid g = new Grid(0, 64, Grid.STONE);
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 64; y++) {
                for (int z = 8; z < 16; z++) {
                    g.set(x, y, z, Grid.SANDSTONE);
                }
            }
        }
        final Vein across = new Vein(0, 0, new int[]{(30 << 8) | (7 << 4) | 5, (30 << 8) | (8 << 4) | 5});
        int off = 0;
        for (int i = 0; i < across.size(); i++) {
            if (g.hostLine(across.x(i), across.y(i), across.z(i)) != g.hostLine(across.x(0), across.y(0), across.z(0))) {
                off++;
            }
        }
        assertEquals(1, off, "the control vein has one member off its line");
    }

    @Test
    void looseHostIsNeverLeftBesideAVein() {
        for (long seed = 0; seed < 300; seed++) {
            final Grid g = new Grid(0, 64, Grid.SAND);
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 64; y++) {
                    for (int z = 0; z < 6; z++) {
                        g.set(x, y, z, Grid.STONE);
                    }
                }
            }
            final Vein v = grow(g, TIN, seed);
            if (v != null) {
                assertEquals(0, Judge.openFaces(g, v, 1), "a vein beside sand, seed " + seed);
            }
        }
    }

    @Test
    void theSameSeedGivesTheSameVein() {
        final Vein a = plan(new Grid(0, 64, Grid.STONE).caves(9, 40), TIN, 77);
        final Vein b = plan(new Grid(0, 64, Grid.STONE).caves(9, 40), TIN, 77);
        assertNotNull(a);
        assertArrayEquals(a.members(), b.members());
        final Vein c = plan(new Grid(0, 64, Grid.STONE).caves(9, 40), TIN, 78);
        assertFalse(java.util.Arrays.equals(a.members(), c.members()), "another seed, another vein");
    }

    @Test
    void stringyVeinsAreWholeToo() {
        for (long seed = 0; seed < 200; seed++) {
            final Grid g = new Grid(0, 64, Grid.STONE).caves(seed, 30);
            final Vein v = grow(g, ore(8, 30, 64, 1, 2, true), seed);
            if (v != null) {
                assertEquals(0, Judge.openFaces(g, v, 1));
                assertTrue(Judge.onePiece(v));
                assertTrue(v.size() <= 64);
            }
        }
    }

    @Test
    void theFinalCheckRefusesABrokenVein() {
        // The planner's own final check, given veins built by hand to break one rule each.
        final Grid g = new Grid(0, 64, Grid.STONE);
        g.set(5, 30, 4, Grid.AIR);
        final int[] row = new int[8];
        for (int i = 0; i < 8; i++) {
            row[i] = (30 << 8) | (6 << 4) | (4 + i);
        }
        assertTrue(VeinPlanner.Checks.whole(g, TIN, new Vein(0, 0, row)).isEmpty(), "a straight row of 8 in stone is whole");
        final int[] beside = row.clone();
        beside[0] = (30 << 8) | (5 << 4) | 5;   // x 5, z 5: touches the air at x 5, z 4, and the row at x 5, z 6
        assertFalse(VeinPlanner.Checks.whole(g, TIN, new Vein(0, 0, beside)).isEmpty(), "a member beside air is refused");
        final int[] seven = java.util.Arrays.copyOf(row, 7);
        assertFalse(VeinPlanner.Checks.whole(g, TIN, new Vein(0, 0, seven)).isEmpty(), "seven blocks are refused");
        final int[] split = row.clone();
        split[7] = (30 << 8) | (9 << 4) | 9;
        assertFalse(VeinPlanner.Checks.whole(g, TIN, new Vein(0, 0, split)).isEmpty(), "two pieces are refused");
    }
}
