package dev.acemagex.instinct.way;

import java.util.Arrays;

/**
 * Every place of an area that a body can come to from where it is let in, by the very steps and moves that a {@link Search} takes; and
 * from which of them it can come back. It knows no price and no best way, only whether there is one. Limbs are not asked for a foothold.
 * What a search finds a way to, it comes to. The other way round there may be a place more: a search leaps only towards its goal, and
 * this one, which has none, to every side.
 */
final class Flood extends Looker {
    /** What is known of a place: walking is cut short there, so that the dear ways are asked too; it can come back from it; it is in water deeper than the body wades. */
    private static final int CUT = 1;
    private static final int BACK = 2;
    private static final int DEEP = 4;

    private final Going going;
    final Sweep sweep;
    final Here here;
    private final Area area;
    /** Whether a way that leads out of the area leads back: so it is for one who only wants to be out of it. */
    private final boolean leaves;
    private final int kx;
    private final int ky;
    private final int kz;

    /** The places, each a number, in the order they were found. */
    int count;
    private int[] at = new int[4096];
    private byte[] mark = new byte[4096];
    private int[] table = new int[8192];

    // the steps between places from which no way back is known yet: for each place the last one that leads there, and for each step where it begins and the one before it
    private int[] into = new int[4096];
    private int[] from = new int[1024];
    private int[] before = new int[1024];
    private int steps;
    private int[] tells = new int[256];

    /** The next place to be looked at for the near ways, for the dear ones, and once more for a dear way back. */
    private int near;
    private int far;
    private int again;
    /** Whether it looks for ways back only, and whether it found one since it last began to; whether what the way being asked offers is known already. */
    private boolean homeward;
    private boolean gained;
    private boolean mute;
    /** Whether some of the land was not to be had. */
    boolean gone;

    /** @param edge the land that none of its ways leads out of, or null for one that may go out */
    Flood(final Floors land, final Body body, final Area area, final Area edge) {
        this.area = area;
        leaves = edge == null;
        going = new Going(body, null, null, edge);
        sweep = new Sweep(land, going);
        sweep.inside = edge != null;
        here = new Here(this, sweep);
        kx = land.x0 * 16;
        ky = land.y0 * Floors.CUBE;
        kz = land.z0 * 16;
        Arrays.fill(table, -1);
    }

    /**
     * It is let in where it stands, at a point: so at every place about that which it can step to. {@code home} says that whoever is
     * back there is back. The same again changes nothing, for one that had to wait for a cube.
     */
    void begins(final double x, final double y, final double z, final boolean home) {
        final double off = here.middle(0);
        final int gx = (int) Math.floor(x - off);
        final int gz = (int) Math.floor(z - off);
        for (int i = 0; i < 4; i++) {
            final int px = gx + (i & 1);
            final int pz = gz + (i >> 1);
            final double ticks = sweep.go(x, z, (int) Math.round(y * Floors.BLOCK), px + off, pz + off, false);
            if (sweep.wants >= 0) return;
            if (Double.isNaN(ticks)) continue;
            final int n = comes(px, sweep.y, pz);
            if (home && n >= 0) back(n);
        }
    }

    /** It is let in at a place, on the ground no higher than {@code limit} and no more than {@code down} beneath, if it can stand there. */
    void enters(final int px, final int pz, final int limit, final int down) {
        if (sweep.under(here.middle(px), here.middle(pz), limit, down, going.tall) && sweep.stands() && limit - sweep.top <= down) comes(px, sweep.top, pz);
    }

    /** Looks about from one more place; true once there is none left. Where a cube is missing the same place comes first in the next call. */
    boolean done() {
        if (near < count) {
            if (looks(near, false)) near++;
        } else if (far < count) { // where walking leads is known by now, so few places are left for them to find
            if ((mark[far] & CUT) == 0 || looks(far, true)) far++;
        } else if (again < count) {
            homeward = true;
            if ((mark[again] & (CUT | BACK)) != CUT || looks(again, true)) again++;
            homeward = false;
        } else if (gained) { // a way back from one place may be one from others too
            gained = false;
            again = 0;
        } else return true;
        return false;
    }

    private boolean looks(final int i, final boolean dear) {
        if (!here.at(x(i), y(i), z(i), i, false)) return false;
        mute = dear;
        for (final Way w : going.near) here.ask(w); // the second time only to see where walking is cut short
        mute = false;
        if (dear) for (final Way w : going.dear) here.ask(w);
        if (sweep.wants >= 0) return false;
        if (here.sunk) mark[i] |= DEEP;
        if (here.cut() && !going.dear.isEmpty()) mark[i] |= CUT;
        return true;
    }

    // ---- what is told of the places ----

    int x(final int i) {
        return (at[i] & Search.ALONG) + kx;
    }

    int y(final int i) {
        return (at[i] >>> 2 * Search.BITS) + ky;
    }

    int z(final int i) {
        return (at[i] >> Search.BITS & Search.ALONG) + kz;
    }

    /** Whether it can come back from there, or out of the area. */
    boolean returns(final int i) {
        return (mark[i] & BACK) != 0;
    }

    boolean deep(final int i) {
        return (mark[i] & DEEP) != 0;
    }

    // ---- what is found ----

    @Override
    void offer(final int start, final Way way, final int px, final int py, final int pz, final double ticks, final double more) {
        if (mute) return;
        final int n = comes(px, py, pz);
        if ((mark[start] & BACK) != 0) return;
        if (n < 0 ? leaves : (mark[n] & BACK) != 0) {
            back(start);
        } else if (n >= 0) {
            if (steps == from.length) {
                from = Arrays.copyOf(from, steps * 2);
                before = Arrays.copyOf(before, steps * 2);
            }
            from[steps] = start;
            before[steps] = into[n];
            into[n] = steps++;
        }
    }

    @Override
    boolean sooner(final int start, final int px, final int py, final int pz, final double ticks) {
        final int n = known(px, py, pz);
        if (n >= 0) return (mark[start] & BACK) == 0 && (mark[n] & BACK) != 0;
        final boolean in = holds(px, py, pz);
        return in ? !homeward : leaves && (mark[start] & BACK) == 0;
    }

    /** It can come back from there, and so from wherever a way leads there. */
    private void back(final int place) {
        int waiting = 0;
        mark[place] |= BACK;
        tells[waiting++] = place;
        gained = true;
        while (waiting > 0) {
            for (int s = into[tells[--waiting]]; s >= 0; s = before[s]) {
                if ((mark[from[s]] & BACK) != 0) continue;
                mark[from[s]] |= BACK;
                if (waiting == tells.length) tells = Arrays.copyOf(tells, waiting * 2);
                tells[waiting++] = from[s];
            }
        }
    }

    @Override
    int cameBy(final int px, final int py, final int pz) {
        final int n = known(px, py, pz);
        return n < near ? n : -1;
    }

    /** It goes everywhere, so no place is any nearer than another. */
    @Override
    double off(final int px, final int pz) {
        return 0;
    }

    @Override
    void ends(final boolean notLoaded) {
        gone |= notLoaded;
    }

    private boolean holds(final int px, final int py, final int pz) {
        return area.holds(here.middle(px), py / 16.0, here.middle(pz), sweep.hint);
    }

    private int key(final int px, final int py, final int pz) {
        return px - kx | pz - kz << Search.BITS | py - ky << 2 * Search.BITS;
    }

    private int known(final int px, final int py, final int pz) {
        if (px < kx || pz < kz || py < ky || px - kx > Search.ALONG || pz - kz > Search.ALONG) return -1;
        return Search.find(table, at, key(px, py, pz));
    }

    /** The number of a place, a new one if it never came there; -1 for one outside the area. */
    private int comes(final int px, final int py, final int pz) {
        final int is = known(px, py, pz);
        if (is >= 0 || !holds(px, py, pz)) return is;
        if (count == at.length) {
            at = Arrays.copyOf(at, count * 2);
            mark = Arrays.copyOf(mark, count * 2);
            into = Arrays.copyOf(into, count * 2);
        }
        at[count] = key(px, py, pz);
        into[count] = -1;
        if (count * 2 >= table.length) {
            table = new int[table.length * 2];
            Arrays.fill(table, -1);
            for (int i = 0; i < count; i++) put(i);
        }
        put(count);
        return count++;
    }

    private void put(final int i) {
        int h = Search.slot(at[i], table.length);
        while (table[h] >= 0) h = h + 1 & table.length - 1;
        table[h] = i;
    }
}
