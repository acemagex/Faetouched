package dev.acemagex.instinct.way;

import java.util.Arrays;
import java.util.List;

/**
 * Takes a body's whole box along a straight line in thought: it must find ground at most a stride up or down all the way, room to
 * stand and to be lifted by each step, and, where it is asked, a foothold for every limb. The land under the box is looked at
 * wherever one of its edges comes to another block, so no corner is cut unseen; footing, and things that fill only a part of their
 * block, every eighth of a block. Holds what it found of the last line; one for each search or follower, since it is not shared.
 */
final class Sweep {
    /** Looks in a block. */
    static final int FINE = 8;
    private static final double HAIR = 1e-6;
    /** What does harm is kept half a block beneath its feet. */
    private static final int HARM_NEAR = 8;
    /** A stretch shorter than this many looks is no leg of its own. */
    private static final int SHORT = FINE;

    final Floors land;
    final Going going;
    private final double half;
    private final Floors.Column col = new Floors.Column();
    private final double[] box = new double[4];

    /** The cube that was missing in the last look, or -1. */
    int wants = -1;
    /** What {@link #under} found: the ground, what hangs over it, water, harm, and whether the map or the land ends there. */
    int top;
    int roof;
    int water;
    boolean harm;
    boolean end;
    boolean gone;
    private boolean odd;

    /** The last line: its number of looks, and for each the ground, the room over it, whether it is wet, and whether it is steep. */
    private int n;
    private int[] ground = new int[256];
    private int[] room = new int[256];
    private boolean[] wet = new boolean[256];
    private boolean[] steep = new boolean[256];
    /** Where the last line ended, and the least room along it. */
    int y;
    int least;
    /** How many blocks of the last line could be gone. */
    double came;
    /** Looks made in all, for whoever counts what this costs. */
    long looks;

    Sweep(final Floors land, final Going going) {
        this.land = land;
        this.going = going;
        half = going.body.wide / 2;
    }

    /**
     * What a box in the middle of x, z would stand on, no higher than {@code limit}.
     *
     * @return false where a cube is missing
     */
    boolean under(final double x, final double z, final int limit, final int down, final int up) {
        box[0] = x - half + HAIR;
        box[1] = z - half + HAIR;
        box[2] = x + half - HAIR;
        box[3] = z + half - HAIR;
        return over(floor(box[0]), floor(box[1]), floor(box[2]), floor(box[3]), limit, down, up, box);
    }

    /** The same for whole columns, from (x0, z0) to (x1, z1); {@code part} as {@link Floors#column} has it. */
    boolean over(final int x0, final int z0, final int x1, final int z1, final int limit, final int down, final int up, final double[] part) {
        top = Floors.NONE;
        roof = Floors.SKY;
        water = Floors.NONE;
        end = false;
        gone = false;
        odd = false;
        int bad = Floors.NONE;
        for (int cz = z0; cz <= z1; cz++) {
            for (int cx = x0; cx <= x1; cx++) {
                looks++;
                if (!land.column(cx, cz, limit, down, up, part, col)) {
                    wants = col.wants;
                    return false;
                }
                top = Math.max(top, col.top);
                roof = Math.min(roof, col.roof);
                water = Math.max(water, col.water);
                if (col.harm) bad = Math.max(bad, col.top);
                end |= col.end;
                gone |= col.gone;
                odd |= col.odd;
            }
        }
        harm = bad != Floors.NONE && bad > top - HARM_NEAR;
        return true;
    }

    /** Whether the body can stand on what was found last. */
    boolean stands() {
        return top != Floors.NONE && roof - top >= going.low && !harm && water - top <= going.wade;
    }

    private static int floor(final double v) {
        return (int) Math.floor(v);
    }

    /**
     * Along a line from where it stands.
     *
     * @param from    the ground it stands on
     * @param footing whether every limb must find a foothold all the way
     * @return the ticks it takes, or NaN where it cannot go (or a cube is missing: {@link #wants})
     */
    double go(final double ax, final double az, final int from, final double bx, final double bz, final boolean footing) {
        final double gap = Math.hypot(bx - ax, bz - az);
        y = from;
        came = 0;
        least = Floors.SKY;
        n = Math.max(1, (int) Math.ceil(gap * FINE - HAIR));
        if (ground.length <= n) {
            ground = new int[n + 256];
            room = new int[n + 256];
            wet = new boolean[n + 256];
            steep = new boolean[n + 256];
        }
        if (!under(ax, az, from + going.step, 2 * going.step, going.tall)) return Double.NaN;
        if (top == Floors.NONE || from - top > going.step || roof - top < going.low) return Double.NaN;
        ground[0] = top;
        room[0] = roof - top;
        wet[0] = water > top;
        y = top;
        if (gap < HAIR) {
            n = 0;
            least = room[0];
            return 0;
        }
        final double ux = (bx - ax) / gap;
        final double uz = (bz - az) / gap;
        final boolean limbs = footing && !going.body.limbs.isEmpty();
        int x0 = floor(box[0]);
        int z0 = floor(box[1]);
        int x1 = floor(box[2]);
        int z1 = floor(box[3]);
        final int sx = ux > 0 ? 1 : -1;
        final int sz = uz > 0 ? 1 : -1;
        // blocks along the line until the box comes into a new row of columns ahead, and until it is out of the last one behind
        double inX = until(ax, ux, sx > 0 ? x1 + 1 : x0, sx);
        double outX = until(ax, ux, sx > 0 ? x0 + 1 : x1, -sx);
        double inZ = until(az, uz, sz > 0 ? z1 + 1 : z0, sz);
        double outZ = until(az, uz, sz > 0 ? z0 + 1 : z1, -sz);
        final double part = gap / n;
        int seen = roof - top;
        for (int i = 1; i <= n; i++) {
            final double here = i == n ? gap : part * i;
            // the columns under it change only where one of its edges crosses from block to block: none of those is passed over
            while (true) {
                final double next = Math.min(Math.min(inX, outX), Math.min(inZ, outZ));
                if (next > here - HAIR) break;
                if (inX < next + HAIR) {
                    if (sx > 0) x1++;
                    else x0--;
                    inX += 1 / Math.abs(ux);
                }
                if (outX < next + HAIR) {
                    if (sx > 0) x0++;
                    else x1--;
                    outX += 1 / Math.abs(ux);
                }
                if (inZ < next + HAIR) {
                    if (sz > 0) z1++;
                    else z0--;
                    inZ += 1 / Math.abs(uz);
                }
                if (outZ < next + HAIR) {
                    if (sz > 0) z0++;
                    else z1--;
                    outZ += 1 / Math.abs(uz);
                }
                if (!comes(ax + ux * next, az + uz * next, x0, z0, x1, z1)) return Double.NaN;
                seen = Math.min(seen, held);
            }
            if (odd) { // things that fill only a part of their column: every eighth of a block then
                if (!comes(ax + ux * here, az + uz * here, x0, z0, x1, z1)) return Double.NaN;
                seen = Math.min(seen, held);
            }
            ground[i] = y;
            room[i] = seen;
            wet[i] = water > y;
            least = Math.min(least, seen);
            seen = roof - y;
            if (limbs && !holds(ax + ux * here, az + uz * here, y, ux, uz)) return Double.NaN;
            came = here;
        }
        markSteep(gap / n);
        double ticks = 0;
        for (int i = 1; i <= n; i++) ticks += gap / n / going.speed(room[i], steep[i], wet[i]);
        return ticks;
    }

    /** Blocks along the line until the edge of the box on that side comes to a border between blocks. */
    private double until(final double from, final double way, final int border, final int side) {
        return Math.abs(way) < 1e-9 ? Double.MAX_VALUE : (border - from - side * (half - HAIR)) / way;
    }

    /** The least room as it came onto the columns it stands on now. */
    private int held;

    /** Its box comes onto other columns: whether it can, a stride up or down; then it stands there. */
    private boolean comes(final double x, final double z, final int x0, final int z0, final int x1, final int z1) {
        final int over = roof;
        box[0] = x - half + HAIR;
        box[1] = z - half + HAIR;
        box[2] = x + half - HAIR;
        box[3] = z + half - HAIR;
        if (!over(x0, z0, x1, z1, y + going.step, 2 * going.step, going.tall, box)) return false;
        if (!stands() || y - top > going.step) return false;
        final int high = Math.max(top, y); // it comes there before it goes down, and is lifted before it goes on
        held = Math.min(roof - high, top > y ? over - top : Floors.SKY);
        y = top;
        return held >= going.low;
    }

    /** Every look that lies in a stretch which rises or falls too much. */
    private void markSteep(final double part) {
        Arrays.fill(steep, 0, n + 1, false);
        if (going.steep >= going.speed) return;
        final int within = Math.max(1, (int) Math.round(going.body.steep.within() / part));
        final int rise = Going.units(going.body.steep.rise());
        int marked = 0;
        for (int i = 1; i <= n; i++) {
            final int was = Math.max(0, i - within);
            if (Math.abs(ground[i] - ground[was]) < rise) continue;
            for (int k = Math.max(marked, was); k <= i; k++) steep[k] = true;
            marked = i;
        }
    }

    /** The last line as legs: one, or several in a row where water or steep ground begins or ends, or the roof makes it slower. */
    void legs(final double ax, final double az, final double bx, final double bz, final Way walk, final Way wade, final List<Leg> out) {
        final double part = Math.hypot(bx - ax, bz - az) / n;
        int begins = 0;
        double pace = going.speed(room[1], steep[1], wet[1]);
        boolean isWet = wet[1];
        double ticks = 0;
        int low = room[1];
        for (int i = 1; i <= n + 1; i++) {
            final double now = i > n ? -1 : going.speed(room[i], steep[i], wet[i]);
            if (i > n || now != pace || wet[i] != isWet) {
                if (i > n || i - 1 - begins >= SHORT && n - i >= SHORT) {
                    final double s = (double) begins / n;
                    final double t = (double) (i - 1) / n;
                    out.add(new Leg(isWet ? wade : walk, ax + (bx - ax) * s, ground[begins] / 16.0, az + (bz - az) * s, ax + (bx - ax) * t, ground[i - 1] / 16.0, az + (bz - az) * t, pace, ticks, low >= Floors.SKY / 2 ? 999 : low / 16.0, Arrays.copyOfRange(ground, begins, i)));
                    if (i > n) return;
                    begins = i - 1;
                    pace = now;
                    isWet = wet[i];
                    ticks = 0;
                    low = room[i];
                } else { // too short for a leg of its own: it goes with the slower
                    pace = Math.min(pace, now);
                    isWet |= wet[i];
                }
            }
            low = Math.min(low, room[i]);
            ticks += part / now;
        }
    }

    /** Whether each limb finds ground within its reach, for a body on {@code y} that faces along (ux, uz). */
    boolean holds(final double x, final double z, final int y, final double ux, final double uz) {
        for (final Limb l : going.body.limbs) {
            final double px = x + ux * l.ahead() + uz * l.left();
            final double pz = z + uz * l.ahead() - ux * l.left();
            if (!foothold(px, pz, y, l)) return false;
        }
        return true;
    }

    private boolean foothold(final double px, final double pz, final int y, final Limb l) {
        final int mx = floor(px);
        final int mz = floor(pz);
        if (firm(mx, mz, y, l)) return true; // nearly always right under it
        if (wants >= 0) return false;
        for (int cz = floor(pz - l.reach()); cz <= floor(pz + l.reach()); cz++) {
            for (int cx = floor(px - l.reach()); cx <= floor(px + l.reach()); cx++) {
                if (cx == mx && cz == mz) continue;
                final double dx = Math.max(0, Math.max(cx - px, px - cx - 1));
                final double dz = Math.max(0, Math.max(cz - pz, pz - cz - 1));
                if (dx * dx + dz * dz > l.reach() * l.reach()) continue;
                if (firm(cx, cz, y, l)) return true;
                if (wants >= 0) return false;
            }
        }
        return false;
    }

    /** Whether a foot can be set down in that column. */
    private boolean firm(final int cx, final int cz, final int y, final Limb l) {
        looks++;
        final int down = (int) (l.down() * Floors.BLOCK);
        final int up = (int) (l.up() * Floors.BLOCK);
        if (!land.column(cx, cz, y + up, up + down, Floors.BLOCK, null, col)) {
            wants = col.wants;
            return false;
        }
        return col.top >= y - down && !col.harm && col.roof - col.top >= HARM_NEAR;
    }
}
