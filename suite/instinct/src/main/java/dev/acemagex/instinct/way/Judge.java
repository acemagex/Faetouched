package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

/**
 * Whether an area would do for a guardian that is not there yet: how much of its ground it can come to from its home and back again,
 * where a player could stand out of its reach, and where one could not climb out. Asked by the steps it will take in play
 * ({@link Flood}). Like a search it does so many places at a time, and names a cube that is missing.
 */
public final class Judge {
    /**
     * What it found, all in columns of blocks.
     *
     * @param ground  those of the area whose bare land lies in it
     * @param reached those that the guardian can come to and back from
     * @param unreached those where a player can stand above ground and dry, or in shallow water, and it can come to no place from which it reaches them; {@code unreachedAt} is one of them, or null
     * @param pits    those from which no way leads a player out of the area; {@code pitAt} is one of them, or null
     * @param looked  places looked at for it
     * @param whole   whether all of the land was there to be read: else it says nothing
     */
    public record Verdict(int ground, int reached, int unreached, int[] unreachedAt, int pits, int[] pitAt, int looked, boolean whole) {
        public double share() {
            return ground == 0 ? 0 : (double) reached / ground;
        }
    }

    /** A player on foot, as the game has one: who runs, jumps over gaps, falls as deep as leaves them alive, swims and sneaks. */
    static final Body PLAYER = Body.walker("player", 0.6).pace("sneak", 0.06, 1.5).pace("run", 0.28, 1.8).step(0.6).jump(1.25).drop(22).wade(1).dives(1)
            .way(new Ways.Leap(1, 4, 1, 22, 0, 1.8, (far, up) -> far * 4)).done();
    private static final double TALL = 1.8;
    /** Blocks beyond the area that the map holds, for whoever leaps out of it. */
    private static final int MORE = 16;
    /** A height of the land stands for the four blocks after it to each side: a player is let in from so much above it to so much beneath. */
    private static final int SLOPE = 4;
    /** The widest area it has a map for, in blocks to every side. */
    public static final double WIDEST = (Floors.MOST - 1) * 8 - MORE;
    /** So many columns read count as a place looked at, as for a search; and what counts as one of what comes after the walks: columns, places of the guardian, places of a player. */
    private static final int READ = 32;
    private static final int COLUMNS = 8;
    private static final int LINKS = 64;
    private static final int STOOD = 4;

    private final Area area;
    private final double x;
    private final double y;
    private final double z;
    private final double reach;
    private final double tall;
    private final Floors land;
    private final Flood guardian;
    private final Flood player;
    /** Where a player may come from outside: x, the height of the land, and z. */
    private final List<int[]> rim = new ArrayList<>();
    private int stage;
    private int next;
    private int wants = -1;
    private Found found;
    private Verdict verdict;

    /**
     * @param x     where the guardian will stand first, on the ground; so with y and z
     * @param reach blocks over the ground from its middle to a player's at which it can hurt them
     */
    public Judge(final Body body, final Area area, final double x, final double y, final double z, final double reach) {
        this.area = area;
        this.x = x;
        this.y = y;
        this.z = z;
        this.reach = reach;
        double high = 0;
        for (final Body.Pace p : body.paces) high = Math.max(high, p.high());
        tall = high;
        final double far = area.radius() + MORE;
        final int x0 = cube(area.x() - far);
        final int y0 = cube(area.y() - far);
        final int z0 = cube(area.z() - far);
        land = new Floors(x0, y0, z0, cube(area.x() + far) - x0 + 1, cube(area.y() + far) - y0 + 1, cube(area.z() + far) - z0 + 1);
        guardian = new Flood(land, body, area, area);
        player = new Flood(land, PLAYER, area, null);
        if (area.land() != null) rim();
    }

    private static int cube(final double at) {
        return (int) Math.floor(at) >> 4;
    }

    /** The land of the area beside such as is not in it. */
    private void rim() {
        final int every = Surface.EVERY;
        for (int px = first(area.x()); px <= area.x() + area.radius(); px += every) {
            for (int pz = first(area.z()); pz <= area.z() + area.radius(); pz += every) {
                if (in(px, pz) && !(in(px - every, pz) && in(px + every, pz) && in(px, pz - every) && in(px, pz + every))) rim.add(new int[] {px, area.land().at(px, pz), pz});
            }
        }
    }

    private int first(final double middle) {
        return Math.ceilDiv((int) Math.ceil(middle - area.radius()), Surface.EVERY) * Surface.EVERY;
    }

    /** Whether the bare land of a column lies in the area. */
    private boolean in(final int px, final int pz) {
        final double high = area.land() == null ? area.y() : area.land().at(px, pz);
        return high != Surface.UNREAD && area.holds(px + 0.5, high, pz + 0.5);
    }

    /** The map it reads, for whoever gives it cubes. */
    public Floors land() {
        return land;
    }

    /** Goes on, at so many places at the most: {@link Search#work}. */
    public Search.Now work(final int places) {
        int left = places;
        wants = -1;
        while (verdict == null && left > 0) {
            final Flood f = stage < 2 ? guardian : player;
            final long before = f.sweep.looks;
            f.sweep.wants = -1;
            final boolean done = switch (stage) {
                case 0, 2 -> {
                    f.begins(x, y, z, stage == 0);
                    yield true;
                }
                case 3 -> {
                    if (next < rim.size()) {
                        final int[] at = rim.get(next);
                        f.enters(at[0], at[2], (at[1] + SLOPE) * Floors.BLOCK, 2 * SLOPE * Floors.BLOCK);
                        if (f.sweep.wants < 0) next++;
                    }
                    yield next >= rim.size();
                }
                case 1, 4 -> f.done();
                default -> {
                    if (found == null) found = new Found();
                    else if (found.done()) verdict = found.verdict();
                    yield false;
                }
            };
            left -= Math.max(1, (int) ((f.sweep.looks - before + READ - 1) / READ));
            if (f.sweep.wants >= 0) {
                wants = f.sweep.wants;
                return Search.Now.WANTS;
            }
            if (done) stage++;
        }
        return verdict == null ? Search.Now.LOOKS : Search.Now.DONE;
    }

    /** The cube it is waiting for: x, y and z, in cubes. */
    public int[] wants() {
        return new int[] {land.cubeX(wants), land.cubeY(wants), land.cubeZ(wants)};
    }

    /** What it found; null until it is done. */
    public Verdict verdict() {
        return verdict;
    }

    // ---- what comes of it ----

    /** All that is counted once both have been everywhere, a little at a time. */
    private final class Found {
        private final int wide = 2 * (int) Math.ceil(area.radius()) + 3;
        private final int x0 = (int) Math.floor(area.x() - area.radius()) - 1;
        private final int z0 = (int) Math.floor(area.z() - area.radius()) - 1;
        /** The guardian's places in each column, one after the other: the last of each, and of each place the one before it. */
        private final int[] last = new int[wide * wide];
        private final int[] before = new int[guardian.count];
        private final int[][] about = about();
        private final BitSet reached = new BitSet();
        private final BitSet unreached = new BitSet();
        private final BitSet pits = new BitSet();
        private int[] unreachedAt;
        private int[] pitAt;
        private int ground;
        // how far it is
        private int columns;
        private int links;
        private int stood;

        /** A few more; true once there are none. */
        boolean done() {
            if (columns < last.length) {
                for (final int end = Math.min(last.length, columns + COLUMNS); columns < end; columns++) {
                    last[columns] = -1;
                    if (in(x0 + columns % wide, z0 + columns / wide)) ground++;
                }
                return false;
            }
            if (links < before.length) {
                for (final int end = Math.min(before.length, links + LINKS); links < end; links++) {
                    final int c = (guardian.z(links) - z0) * wide + guardian.x(links) - x0;
                    before[links] = last[c];
                    last[c] = links;
                    if (guardian.returns(links)) reached.set(c);
                }
                return false;
            }
            for (final int end = Math.min(player.count, stood + STOOD); stood < end; stood++) stands(stood);
            return stood >= player.count;
        }

        /** What is to be said of a place that a player comes to. */
        private void stands(final int i) {
            final int px = player.x(i);
            final int py = player.y(i);
            final int pz = player.z(i);
            final int c = (pz - z0) * wide + px - x0;
            if (!player.returns(i)) {
                pits.set(c);
                if (pitAt == null) pitAt = new int[] {px, Math.floorDiv(py, Floors.BLOCK), pz};
            }
            if (player.deep(i) || unreached.get(c) || reaches(px, py, pz, about, last, before, x0, z0, wide) || !above(px, py, pz)) return;
            unreached.set(c);
            if (unreachedAt == null) unreachedAt = new int[] {px, Math.floorDiv(py, Floors.BLOCK), pz};
        }

        Verdict verdict() {
            return new Verdict(ground, reached.cardinality(), unreached.cardinality(), unreachedAt, pits.cardinality(), pitAt, guardian.count + player.count, !guardian.gone && !player.gone);
        }
    }

    /** The steps from a player's column to every place of the guardian within its reach, the shortest first. */
    private int[][] about() {
        final double off = guardian.here.middle(0) - player.here.middle(0);
        final int most = (int) Math.ceil(reach) + 1;
        final List<int[]> out = new ArrayList<>();
        for (int dx = -most; dx <= most; dx++) for (int dz = -most; dz <= most; dz++) if (Math.hypot(dx + off, dz + off) <= reach) out.add(new int[] {dx, dz});
        out.sort(Comparator.comparingDouble(d -> Math.hypot(d[0] + off, d[1] + off)));
        return out.toArray(new int[0][]);
    }

    /** Whether the guardian can come to where it reaches a player there: near enough, and its box beside theirs in height. */
    private boolean reaches(final int px, final int py, final int pz, final int[][] about, final int[] last, final int[] before, final int x0, final int z0, final int wide) {
        for (final int[] d : about) {
            final int gx = px + d[0] - x0;
            final int gz = pz + d[1] - z0;
            if (gx < 0 || gz < 0 || gx >= wide || gz >= wide) continue;
            for (int i = last[gz * wide + gx]; i >= 0; i = before[i]) if (py < guardian.y(i) + tall * Floors.BLOCK && py + TALL * Floors.BLOCK > guardian.y(i)) return true;
        }
        return false;
    }

    /** Whether a place lies on the land or over it, and not in a cave: from in there nobody sees far. */
    private boolean above(final int px, final int py, final int pz) {
        return area.land() == null || !(py / 16.0 < area.land().lowest(px + 0.5, pz + 0.5) - 1);
    }
}
