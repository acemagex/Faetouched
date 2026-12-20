package dev.acemagex.lode.gen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.util.RandomSource;

/**
 * Finds a place for one vein and grows it there, all or nothing (sketch section 4). Pure: it reads only through a
 * {@link ChunkView} and returns a {@link Vein} or {@code null}, so the generator writes only whole veins and the tests
 * run without the game.
 */
public final class VeinPlanner {

    /** The six face directions. */
    static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /** Counts kept across plans, for the generator's numbers (sketch section 10). Not thread-safe: one per caller. */
    public static final class Counters {
        public long failedSearches;
        public long recheckFailures;
    }

    private VeinPlanner() {
    }

    /** A packed local position: x and z 0 to 15, y offset from the chunk's minimum. */
    static int pack(final int x, final int y, final int z, final int minY) {
        return ((y - minY) << 8) | (z << 4) | x;
    }

    static int x(final int p) {
        return p & 15;
    }

    static int z(final int p) {
        return (p >> 4) & 15;
    }

    static int y(final int p, final int minY) {
        return (p >> 8) + minY;
    }

    /** The size drawn for one vein: a triangle from {@code sizeMin} to {@code sizeMax}, its peak at {@code sizeTypical}. */
    public static int drawSize(final OreParams o, final RandomSource random) {
        final int a = o.sizeMin(), b = o.sizeMax(), c = o.sizeTypical();
        final double u = random.nextDouble();
        if (b == a) {
            return a;
        }
        final double f = (c - a) / (double) (b - a);
        final double v = u < f ? a + Math.sqrt(u * (b - a) * (c - a)) : b - Math.sqrt((1 - u) * (b - a) * (b - c));
        return Math.max(a, Math.min(b, (int) Math.round(v)));
    }

    /** The y of a vein's first block: uniform, or (triangle) the mean of two uniform draws. */
    public static int drawHeight(final OreParams o, final RandomSource random) {
        final int span = o.heightMax() - o.heightMin() + 1;
        if (!o.heightTriangle()) {
            return o.heightMin() + random.nextInt(span);
        }
        return o.heightMin() + (random.nextInt(span) + random.nextInt(span)) / 2;
    }

    /**
     * Plans one vein of the ore in the view: draws its size, then tries up to {@code tries} spots, growing each face to
     * face until it reaches the size or cannot. Returns the first whole vein that passes the final check, or
     * {@code null}. Draws from {@code random} in a fixed order, so the same view and seed give the same vein.
     */
    public static Vein plan(final ChunkView view, final OreParams o, final RandomSource random, final Counters counters) {
        final int n = drawSize(o, random);
        final int m = o.margin();
        final Bounds bounds = new Bounds(m, 15 - m, view.minY() + o.cover(), view.maxY() - 1 - o.cover());
        for (int t = 0; t < o.tries(); t++) {
            final int x = m + random.nextInt(16 - 2 * m);
            final int z = m + random.nextInt(16 - 2 * m);
            final int y = drawHeight(o, random);
            final Vein vein = grow(view, o, random, bounds, n, x, y, z);
            if (vein == null) {
                counters.failedSearches++;
                continue;
            }
            if (!Checks.whole(view, o, vein).isEmpty()) {
                counters.recheckFailures++;
                continue;
            }
            return vein;
        }
        return null;
    }

    /**
     * The growth alone, from one spot, to exactly {@code n} blocks or nothing, without the final check {@link #plan}
     * adds: so a test can judge what growth gives, and a fault in it is not hidden by the check behind it.
     */
    public static Vein growAt(final ChunkView view, final OreParams o, final RandomSource random, final int n,
                              final int x, final int y, final int z) {
        final int m = o.margin();
        return grow(view, o, random, new Bounds(m, 15 - m, view.minY() + o.cover(), view.maxY() - 1 - o.cover()), n, x, y, z);
    }

    /** Where a vein's blocks may lie: x and z from {@code lo} to {@code hi}, y from {@code yLo} to {@code yHi}. */
    record Bounds(int lo, int hi, int yLo, int yHi) {
        boolean holds(final int x, final int y, final int z) {
            return x >= lo && x <= hi && z >= lo && z <= hi && y >= yLo && y <= yHi;
        }
    }

    private static Vein grow(final ChunkView view, final OreParams o, final RandomSource random, final Bounds bounds,
                             final int n, final int sx, final int sy, final int sz) {
        if (!bounds.holds(sx, sy, sz)) {
            return null;
        }
        final int line = view.hostLine(sx, sy, sz);
        if (line < 0 || !view.biome(sx, sy, sz)) {
            return null;
        }
        final int minY = view.minY();
        final Set<Integer> members = new LinkedHashSet<>();
        if (!eligible(view, o, bounds, members, line, sx, sy, sz)) {
            return null;
        }
        final int start = pack(sx, sy, sz, minY);
        members.add(start);
        // Only eligible blocks are candidates. A new member never makes a candidate ineligible (it only turns a cover
        // block into a member), so a candidate stays eligible; a block found ineligible is looked at again each time a
        // new member touches it, since that member may be what it lacked.
        final Set<Integer> candidates = new LinkedHashSet<>();
        addNeighbours(view, o, bounds, members, candidates, line, start);
        int last = start;
        while (members.size() < n) {
            final int next = pick(view, o, random, candidates, start, last);
            if (next < 0) {
                return null;
            }
            members.add(next);
            candidates.remove(next);
            addNeighbours(view, o, bounds, members, candidates, line, next);
            last = next;
        }
        final int[] out = new int[members.size()];
        int i = 0;
        for (final int p : members) {
            out[i++] = p;
        }
        return new Vein(line, minY, out);
    }

    private static void addNeighbours(final ChunkView view, final OreParams o, final Bounds bounds,
                                      final Set<Integer> members, final Set<Integer> candidates, final int line,
                                      final int p) {
        final int minY = view.minY();
        final int x = x(p), y = y(p, minY), z = z(p);
        for (final int[] f : FACES) {
            final int nx = x + f[0], ny = y + f[1], nz = z + f[2];
            if (!bounds.holds(nx, ny, nz)) {
                continue;
            }
            final int q = pack(nx, ny, nz, minY);
            if (!members.contains(q) && !candidates.contains(q) && eligible(view, o, bounds, members, line, nx, ny, nz)) {
                candidates.add(q);
            }
        }
    }

    /**
     * Takes the next block among the candidates (all eligible): {@code round}, the one nearest the first block with a
     * little jitter; {@code stringy}, a random one touching the last block taken, else any. Returns -1 when there is none.
     */
    private static int pick(final ChunkView view, final OreParams o, final RandomSource random,
                            final Set<Integer> candidates, final int start, final int last) {
        final int minY = view.minY();
        if (candidates.isEmpty()) {
            return -1;
        }
        final List<Integer> eligible = new ArrayList<>(candidates);
        if (o.stringy()) {
            final List<Integer> touching = new ArrayList<>();
            for (final int q : eligible) {
                if (faceTouch(q, last, minY)) {
                    touching.add(q);
                }
            }
            final List<Integer> from = touching.isEmpty() ? eligible : touching;
            return from.get(random.nextInt(from.size()));
        }
        int best = -1;
        double bestScore = Double.MAX_VALUE;
        final int sx = x(start), sy = y(start, minY), sz = z(start);
        for (final int q : eligible) {
            final int dx = x(q) - sx, dy = y(q, minY) - sy, dz = z(q) - sz;
            final double score = dx * dx + dy * dy + dz * dz + random.nextDouble() * 4.0;
            if (score < bestScore) {
                bestScore = score;
                best = q;
            }
        }
        return best;
    }

    private static boolean faceTouch(final int a, final int b, final int minY) {
        final int d = Math.abs(x(a) - x(b)) + Math.abs(y(a, minY) - y(b, minY)) + Math.abs(z(a) - z(b));
        return d == 1;
    }

    /**
     * Whether a block may join the vein: inside the bounds, on the vein's host line, not a vein block, every block out to
     * the cover thickness along each face a member or cover, and no other vein's block nearer than the larger of the two
     * veins' spacings, looked for out to {@code widest - 1} and clipped to the chunk (sketch section 4).
     */
    static boolean eligible(final ChunkView view, final OreParams o, final Bounds bounds, final Set<Integer> members,
                            final int line, final int x, final int y, final int z) {
        if (!bounds.holds(x, y, z) || view.hostLine(x, y, z) != line || view.vein(x, y, z)) {
            return false;
        }
        final int minY = view.minY();
        for (final int[] f : FACES) {
            for (int k = 1; k <= o.cover(); k++) {
                final int qx = x + f[0] * k, qy = y + f[1] * k, qz = z + f[2] * k;
                if (!members.contains(pack(qx, qy, qz, minY)) && !view.cover(qx, qy, qz)) {
                    return false;
                }
            }
        }
        return clearOfOtherVeins(view, o, x, y, z);
    }

    /**
     * No other vein's block closer to this block than the larger of the two veins' spacings, the distance being the
     * largest of the three axis gaps; looked for out to the widest spacing of any ore, inside the chunk (the margin
     * keeps the chunk's neighbours far enough).
     */
    static boolean clearOfOtherVeins(final ChunkView view, final OreParams o, final int x, final int y, final int z) {
        final int r = o.widest() - 1;
        for (int dx = -r; dx <= r; dx++) {
            final int qx = x + dx;
            if (qx < 0 || qx > 15) {
                continue;
            }
            for (int dz = -r; dz <= r; dz++) {
                final int qz = z + dz;
                if (qz < 0 || qz > 15) {
                    continue;
                }
                for (int dy = -r; dy <= r; dy++) {
                    final int qy = y + dy;
                    if (qy < view.minY() || qy >= view.maxY()) {
                        continue;
                    }
                    final int theirs = view.veinSpacing(qx, qy, qz);
                    if (theirs > 0) {
                        final int d = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
                        if (d < Math.max(o.spacing(), theirs)) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    /** One planned vein: its host line and its members' packed positions, in the order they were taken. */
    public record Vein(int line, int minY, int[] members) {

        public int size() {
            return members.length;
        }

        public int x(final int i) {
            return VeinPlanner.x(members[i]);
        }

        public int y(final int i) {
            return VeinPlanner.y(members[i], minY);
        }

        public int z(final int i) {
            return VeinPlanner.z(members[i]);
        }

        /** The member nearest the members' mean position (the record's centre). */
        public int centre() {
            double mx = 0, my = 0, mz = 0;
            for (int i = 0; i < members.length; i++) {
                mx += x(i);
                my += y(i);
                mz += z(i);
            }
            mx /= members.length;
            my /= members.length;
            mz /= members.length;
            int best = 0;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < members.length; i++) {
                final double d = (x(i) - mx) * (x(i) - mx) + (y(i) - my) * (y(i) - my) + (z(i) - mz) * (z(i) - mz);
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            return best;
        }

        Set<Integer> set() {
            final Set<Integer> s = new HashSet<>();
            for (final int p : members) {
                s.add(p);
            }
            return s;
        }
    }

    /**
     * The final check of a finished vein, independent of how it was grown: returns the rules it breaks, empty when
     * whole. Used by the planner on every vein before it is returned, and by the tests on what any planner returns.
     */
    public static final class Checks {

        private Checks() {
        }

        public static List<String> whole(final ChunkView view, final OreParams o, final Vein vein) {
            final List<String> out = new ArrayList<>();
            final int minY = view.minY();
            final Set<Integer> set = vein.set();
            if (set.size() != vein.size()) {
                out.add("repeated member");
            }
            if (vein.size() < Math.max(OreParams.FLOOR, o.sizeMin()) || vein.size() > Math.min(OreParams.CEILING, o.sizeMax())) {
                out.add("size " + vein.size());
            }
            final int m = o.margin();
            final Bounds bounds = new Bounds(m, 15 - m, minY + o.cover(), view.maxY() - 1 - o.cover());
            for (int i = 0; i < vein.size(); i++) {
                final int x = vein.x(i), y = vein.y(i), z = vein.z(i);
                if (!bounds.holds(x, y, z)) {
                    out.add("outside the margin at " + x + "," + y + "," + z);
                    continue;
                }
                if (view.hostLine(x, y, z) != vein.line()) {
                    out.add("not on host line " + vein.line() + " at " + x + "," + y + "," + z);
                }
                if (view.vein(x, y, z)) {
                    out.add("already a vein block at " + x + "," + y + "," + z);
                }
                for (final int[] f : FACES) {
                    for (int k = 1; k <= o.cover(); k++) {
                        final int qx = x + f[0] * k, qy = y + f[1] * k, qz = z + f[2] * k;
                        if (!set.contains(pack(qx, qy, qz, minY)) && !view.cover(qx, qy, qz)) {
                            out.add("open face at " + qx + "," + qy + "," + qz);
                        }
                    }
                }
                if (!clearOfOtherVeins(view, o, x, y, z)) {
                    out.add("another vein too near " + x + "," + y + "," + z);
                }
            }
            if (!onePiece(vein, set, minY)) {
                out.add("not one piece");
            }
            return out;
        }

        static boolean onePiece(final Vein vein, final Set<Integer> set, final int minY) {
            if (vein.size() == 0) {
                return false;
            }
            final Set<Integer> seen = new HashSet<>();
            final ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(vein.members()[0]);
            seen.add(vein.members()[0]);
            while (!queue.isEmpty()) {
                final int p = queue.poll();
                for (final int[] f : FACES) {
                    final int nx = x(p) + f[0], ny = y(p, minY) + f[1], nz = z(p) + f[2];
                    if (nx < 0 || nx > 15 || nz < 0 || nz > 15) {
                        continue;
                    }
                    final int q = pack(nx, ny, nz, minY);
                    if (set.contains(q) && seen.add(q)) {
                        queue.add(q);
                    }
                }
            }
            return seen.size() == set.size();
        }
    }
}
