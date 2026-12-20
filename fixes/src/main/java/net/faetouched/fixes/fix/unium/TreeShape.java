package net.faetouched.fixes.fix.unium;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The blocks a Dynamic Trees tree code ("JoCode") becomes, worked out without a level: its branch cells and the leaf
 * cells its leaf cluster makes round the branch ends, as offsets from the tree's soil block (0, 0, 0).
 *
 * <p>Plain Java on purpose (no Minecraft or Dynamic Trees types), so the tracing is unit-tested on its own. The
 * instruction format is Dynamic Trees 1.7.2's ({@code worldgen/JoCode}): 0-5 are a step in the direction with that
 * 3D data value (down, up, north, south, west, east), 6 starts a fork, 7 returns from it; a facing remaps the four
 * horizontal steps. Leaves follow its worldgen inflator: a cluster stamped (keeping the higher value) on every branch
 * end, inside a leaf map {@code 2 * radius + cluster length} wide and {@code mapHeight} tall from the first branch
 * cell; leaf cells are the non-zero cells that are not branches. Then worldgen's rot ({@link #rot}). What generation adds later
 * (leaf ageing, the leaves a rotted branch leaves behind, vines, fruit, a tree another tree's branch blocked) is not
 * modelled.
 */
public final class TreeShape {

    static final int FORK = 6;
    static final int RETURN = 7;

    // Per facing (Direction ordinal: down, up, north, south, west, east), instruction -> instruction.
    private static final int[][] DIR_MAP = {
            {0, 1, 2, 3, 4, 5, 6, 7},
            {0, 1, 2, 3, 4, 5, 6, 7},
            {0, 1, 2, 3, 4, 5, 6, 7},
            {0, 1, 3, 2, 5, 4, 6, 7},
            {0, 1, 5, 4, 2, 3, 6, 7},
            {0, 1, 4, 5, 3, 2, 6, 7},
    };
    private static final int[] DX = {0, 0, 0, 0, -1, 1};
    private static final int[] DY = {-1, 1, 0, 0, 0, 0};
    private static final int[] DZ = {0, 0, -1, 1, 0, 0};

    /** Branch cells as {x, y, z} triples, in placement order. */
    public final int[] branches;
    /** Leaf cells as {x, y, z} triples. */
    public final int[] leaves;
    /** The highest y of any cell (branch or leaf), over the soil block. */
    public final int top;
    /** The widest horizontal reach of any cell from the trunk column (Chebyshev). */
    public final int reach;

    private TreeShape(int[] branches, int[] leaves) {
        this.branches = branches;
        this.leaves = leaves;
        int t = 0;
        int r = 0;
        for (int[] cells : new int[][]{branches, leaves}) {
            for (int i = 0; i < cells.length; i += 3) {
                t = Math.max(t, cells[i + 1]);
                r = Math.max(r, Math.max(Math.abs(cells[i]), Math.abs(cells[i + 2])));
            }
        }
        this.top = t;
        this.reach = r;
    }

    /**
     * Traces a code's branches.
     *
     * @param instructions the code's instruction bytes, unrotated
     * @param facing       the facing's Direction ordinal (0-5)
     * @return branch cells as {x, y, z} triples and, parallel to them, whether each is an end (a twig)
     */
    static Traced trace(byte[] instructions, int facing) {
        // Dynamic Trees reads instruction i as unfacingMap[i], where unfacing swaps west and east in the facing.
        final int unfacing = facing == 4 ? 5 : facing == 5 ? 4 : facing;
        final int[] map = DIR_MAP[unfacing];
        final Map<Long, Integer> index = new HashMap<>();
        final List<int[]> cells = new ArrayList<>();
        final List<Boolean> hasChild = new ArrayList<>();
        trace(instructions, map, 0, 0, 0, 0, -1, index, cells, hasChild);
        final int[] out = new int[cells.size() * 3];
        final boolean[] twig = new boolean[cells.size()];
        for (int i = 0; i < cells.size(); i++) {
            out[i * 3] = cells.get(i)[0];
            out[i * 3 + 1] = cells.get(i)[1];
            out[i * 3 + 2] = cells.get(i)[2];
            twig[i] = !hasChild.get(i);
        }
        return new Traced(out, twig);
    }

    // Mirrors JoCode.generateFork: returns the instruction position after this fork.
    private static int trace(byte[] code, int[] map, int pos, int x, int y, int z, int parent,
                             Map<Long, Integer> index, List<int[]> cells, List<Boolean> hasChild) {
        int at = parent;
        while (pos < code.length) {
            final int c = map[code[pos] & 7];
            if (c == FORK) {
                pos = trace(code, map, pos + 1, x, y, z, at, index, cells, hasChild);
            } else if (c == RETURN) {
                return pos + 1;
            } else {
                x += DX[c];
                y += DY[c];
                z += DZ[c];
                final long key = key(x, y, z);
                Integer i = index.get(key);
                if (i == null) {
                    i = cells.size();
                    index.put(key, i);
                    cells.add(new int[]{x, y, z});
                    hasChild.add(false);
                }
                if (at >= 0 && at != i) {
                    hasChild.set(at, true);
                }
                at = i;
                pos++;
            }
        }
        return pos;
    }

    /**
     * The whole shape: branches traced, then the leaf cluster stamped on every branch end.
     *
     * @param instructions the code, unrotated
     * @param facing       the facing's Direction ordinal
     * @param radius       the Poisson disc radius the code is for (sets the leaf map's width)
     * @param cluster      the leaf cluster's non-zero cells as {dx, dy, dz} offsets from its centre
     * @param clusterLenX  the cluster map's x length
     * @param clusterLenZ  the cluster map's z length
     * @param mapHeight    the species' worldgen leaf map height
     * @param leavesHoldAll whether the leaves hold branches of any thickness (palm leaves), not only twigs
     */
    public static TreeShape of(byte[] instructions, int facing, int radius, int[] cluster, int clusterLenX, int clusterLenZ,
                               int mapHeight, boolean leavesHoldAll) {
        final Traced t = trace(instructions, facing);
        final int lenX = radius * 2 + clusterLenX;
        final int lenZ = radius * 2 + clusterLenZ;
        // The map is centred on the first branch cell above the soil (0, 1, 0): x from -lenX/2, y from 1.
        final int minX = -(lenX / 2);
        final int minZ = -(lenZ / 2);
        final boolean[] leaf = new boolean[lenX * lenZ * mapHeight];
        final boolean[] branch = new boolean[lenX * lenZ * mapHeight];
        for (int i = 0; i < t.cells.length; i += 3) {
            final int bi = cell(t.cells[i], t.cells[i + 1], t.cells[i + 2], minX, minZ, lenX, lenZ, mapHeight);
            if (bi >= 0) {
                branch[bi] = true;
            }
        }
        for (int i = 0; i < t.twig.length; i++) {
            if (!t.twig[i]) {
                continue;
            }
            final int x = t.cells[i * 3];
            final int y = t.cells[i * 3 + 1];
            final int z = t.cells[i * 3 + 2];
            for (int k = 0; k < cluster.length; k += 3) {
                final int li = cell(x + cluster[k], y + cluster[k + 1], z + cluster[k + 2], minX, minZ, lenX, lenZ, mapHeight);
                if (li >= 0) {
                    leaf[li] = true;
                }
            }
        }
        final List<Integer> out = new ArrayList<>();
        for (int yy = 0; yy < mapHeight; yy++) {
            for (int zz = 0; zz < lenZ; zz++) {
                for (int xx = 0; xx < lenX; xx++) {
                    final int li = (yy * lenZ + zz) * lenX + xx;
                    if (leaf[li] && !branch[li]) {
                        out.add(xx + minX);
                        out.add(yy + 1);
                        out.add(zz + minZ);
                    }
                }
            }
        }
        final int[] leaves = new int[out.size()];
        for (int i = 0; i < leaves.length; i++) {
            leaves[i] = out.get(i);
        }
        return new TreeShape(rot(t, leaves, leavesHoldAll), leaves);
    }

    /**
     * A shape of branches only, unrotted: for a species whose leaves have no leaf cluster (a cactus-like kit), where
     * neither the leaf stamping nor the rot, which needs leaves, applies.
     */
    public static TreeShape branchesOnly(byte[] instructions, int facing) {
        return new TreeShape(trace(instructions, facing).cells, new int[0]);
    }

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    /**
     * Dynamic Trees' worldgen rot, as {@code Species.handleRot} and {@code BasicBranchBlock.checkForRot} do it in rapid
     * mode: a branch end stays only if at least one neighbour is a branch and at least two are branches or leaves;
     * otherwise it rots, and its branch neighbours are checked in turn. The soil holds only the cell straight above it
     * ({@code SoilBlock.branchSupport}), and leaves hold only twigs, the thinnest branches: every other branch cell is
     * made thicker by worldgen's inflator ({@code DynamicLeavesBlock.branchSupport}); palm leaves hold any branch
     * ({@code PalmLeavesProperties}). So branches whose leaves the leaf map could not hold (above its height) rot back
     * to where two branches meet or leaves are.
     *
     * @return the branch cells that remain, in their traced order
     */
    static int[] rot(Traced t, int[] leaves, boolean leavesHoldAll) {
        final Map<Long, Integer> branches = new HashMap<>();
        for (int i = 0; i < t.cells.length; i += 3) {
            branches.put(key(t.cells[i], t.cells[i + 1], t.cells[i + 2]), i / 3);
        }
        final java.util.Set<Long> leafSet = new java.util.HashSet<>();
        for (int i = 0; i < leaves.length; i += 3) {
            leafSet.add(key(leaves[i], leaves[i + 1], leaves[i + 2]));
        }
        final boolean[] gone = new boolean[t.twig.length];
        final java.util.ArrayDeque<Integer> work = new java.util.ArrayDeque<>();
        for (int i = 0; i < t.twig.length; i++) {
            if (t.twig[i]) {
                work.add(i);
            }
        }
        while (!work.isEmpty()) {
            final int i = work.poll();
            if (gone[i]) {
                continue;
            }
            final int x = t.cells[i * 3];
            final int y = t.cells[i * 3 + 1];
            final int z = t.cells[i * 3 + 2];
            int branch = 0;
            int leaf = 0;
            if (x == 0 && y == 1 && z == 0) {
                branch++; // the soil below
            }
            final boolean twig = t.twig[i];
            for (int[] d : SIDES) {
                final long k = key(x + d[0], y + d[1], z + d[2]);
                final Integer n = branches.get(k);
                if (n != null && !gone[n]) {
                    branch++;
                } else if ((twig || leavesHoldAll) && leafSet.contains(k)) {
                    leaf++;
                }
            }
            if (branch >= 1 && branch + leaf >= 2) {
                continue;
            }
            gone[i] = true;
            for (int[] d : SIDES) {
                final Integer n = branches.get(key(x + d[0], y + d[1], z + d[2]));
                if (n != null && !gone[n]) {
                    work.add(n);
                }
            }
        }
        final List<Integer> kept = new ArrayList<>();
        for (int i = 0; i < gone.length; i++) {
            if (!gone[i]) {
                kept.add(t.cells[i * 3]);
                kept.add(t.cells[i * 3 + 1]);
                kept.add(t.cells[i * 3 + 2]);
            }
        }
        final int[] out = new int[kept.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = kept.get(i);
        }
        return out;
    }

    private static int cell(int x, int y, int z, int minX, int minZ, int lenX, int lenZ, int mapHeight) {
        final int lx = x - minX;
        final int ly = y - 1;
        final int lz = z - minZ;
        if (lx < 0 || lx >= lenX || lz < 0 || lz >= lenZ || ly < 0 || ly >= mapHeight) {
            return -1;
        }
        return (ly * lenZ + lz) * lenX + lx;
    }

    private static long key(int x, int y, int z) {
        return ((long) (x & 0xFFFFF) << 40) | ((long) (y & 0xFFFFF) << 20) | (z & 0xFFFFF);
    }

    /** Traced branches: {x, y, z} triples and, per cell, whether it is an end. */
    record Traced(int[] cells, boolean[] twig) {

        @Override
        public boolean equals(Object o) {
            return o instanceof Traced other && Arrays.equals(cells, other.cells) && Arrays.equals(twig, other.twig);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(cells) + Arrays.hashCode(twig);
        }

        @Override
        public String toString() {
            return "Traced" + Arrays.toString(cells);
        }
    }
}
