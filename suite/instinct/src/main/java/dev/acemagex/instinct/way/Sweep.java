package dev.acemagex.instinct.way;

import java.util.Arrays;
import java.util.List;

/**
 * Takes a body's whole box along a straight line in thought: it must find ground at most a stride up or down all the way, room to
 * stand and to be lifted by each step, and, where it is asked, a foothold for every limb. The land under the box is looked at
 * wherever one of its edges comes to another block, or to where a thing begins or ends that fills only a part of its block: so
 * nothing is passed over unseen, and a line that can be gone can be gone from any point along it. Footing is looked at every eighth
 * of a block. Holds what it found of the last line; one for each search or follower, since it is not shared.
 */
final class Sweep {
    /** Looks in a block. */
    static final int FINE = 8;
    private static final double HAIR = 1e-6;
    /** What does harm is kept half a block beneath its feet. */
    private static final int HARM_NEAR = 8;
    /** Where it stands in what harms, it may go so many blocks through that to get out of it: a step to any side. */
    private static final double FLEES = 1.5;
    /** How far before a step one move ends that may not take it. */
    private static final double SHY = 0.002;
    /** A faster stretch shorter than this many looks is no leg of its own. */
    private static final int SHORT = FINE;

    final Floors land;
    final Going going;
    /** The land that no line leads out of: the ground may rise out of it between two ends that lie inside. */
    final Area edge;
    /** Whether something would have led out of it. */
    boolean out;
    /** Whether the whole way begins inside the edge: then a line from where a step lifted it over the edge does not come from outside. */
    boolean inside;
    /** In water deeper than it wades a tick counts for so many: it goes on there only to come out, and mostly by the nearest shore. A placeholder. */
    static final double SINKS = 10;
    /** Whether it is in such water, or on a shoal amid it, and on its way out: then a line may lead through that. */
    boolean adrift;
    /** Whether something would have led into such water. */
    boolean deeper;
    private final double half;
    private final Floors.Column col = new Floors.Column();

    /** The cube that was missing in the last look, or -1. */
    int wants = -1;
    /** What {@link #under} found: the ground, what hangs over it, water, harm, and whether the map or the land ends there. */
    int top;
    int roof;
    int water;
    boolean harm;
    boolean end;
    boolean gone;
    /** Whether it floats there and does not stand, as one that swims; and whether on water that runs. */
    boolean floats;
    private boolean streams;
    /** Whether its body swims. */
    private final boolean swimmer;
    /** The water for one that swims; null until it is asked for. */
    private Depths depths;

    // the four edges of the box: its least x and z, its greatest x and z
    /** Where each was as the line began, and how far it goes along its axis for each block of the line. */
    private final double[] began = new double[4];
    private final double[] goes = new double[4];
    /** The sixteenth of a block that each is in by now. */
    private final int[] cells = new int[4];
    /** Blocks along the line until each comes to the next border, and the sixteenth it is in then. */
    private final double[] until = new double[4];
    private final int[] then = new int[4];
    /** The borders there are in a block, along x and along z: a bit for each sixteenth on which something under the box begins or ends. */
    private final int[] borders = new int[2];

    /** The last line: its number of looks, and for each the ground, the room over it, how it goes there ({@link Going#DRY}), whether that counts for more, and whether it is steep. */
    private int n;
    private int[] ground = new int[256];
    private int[] room = new int[256];
    private byte[] how = new byte[256];
    private boolean[] deep = new boolean[256];
    private boolean[] steep = new boolean[256];
    /** Where the last line ended, and the least room along it. */
    int y;
    int least;
    /** How many blocks of the last line could be gone. */
    double came;
    /**
     * The highest ground that one move may come to, for whoever asks how far it gets in one; and how far that is, in blocks along
     * the last line: right before the step that is too much, and past the one before it, however near to each other they are.
     */
    int reach = Integer.MAX_VALUE;
    double reaches;
    /** The ground right after that; NONE where nothing was too much. */
    int lifts;
    /** For whoever asks its land about places along its way. */
    final Surface.Hint hint = new Surface.Hint();
    /** Looks made in all, for whoever counts what this costs. */
    long looks;

    Sweep(final Floors land, final Going going) {
        this.land = land;
        this.going = going;
        half = going.body.wide / 2;
        edge = going.edge;
        col.draft = going.draft;
        swimmer = going.draft > 0;
    }

    /** The water of this land for its body. */
    Depths depths() {
        if (depths == null) depths = new Depths(land, going);
        return depths;
    }

    /**
     * What a box in the middle of x, z would stand on, no higher than {@code limit}.
     *
     * @return false where a cube is missing
     */
    boolean under(final double x, final double z, final int limit, final int down, final int up) {
        began[0] = x - half + HAIR;
        began[1] = z - half + HAIR;
        began[2] = x + half - HAIR;
        began[3] = z + half - HAIR;
        for (int e = 0; e < 4; e++) cells[e] = (int) Math.floor(began[e] * Floors.BLOCK);
        return here(limit, down, up);
    }

    /** The same where its edges are now. */
    private boolean here(final int limit, final int down, final int up) {
        return over(cells[0] >> 4, cells[1] >> 4, cells[2] >> 4, cells[3] >> 4, limit, down, up, cells);
    }

    /** The same for whole columns, from (x0, z0) to (x1, z1); {@code box} as {@link Floors#column} has it. */
    boolean over(final int x0, final int z0, final int x1, final int z1, final int limit, final int down, final int up, final int[] box) {
        top = Floors.NONE;
        roof = Floors.SKY;
        water = Floors.NONE;
        end = false;
        gone = false;
        floats = false;
        streams = false;
        borders[0] = 1;
        borders[1] = 1;
        int bad = Floors.NONE;
        for (int cz = z0; cz <= z1; cz++) {
            for (int cx = x0; cx <= x1; cx++) {
                looks++;
                if (!land.column(cx, cz, limit, down, up, box, col)) {
                    wants = col.wants;
                    return false;
                }
                if (swimmer) {
                    if (col.top >= top) floats = col.floats && (floats || col.top > top);
                    streams |= col.floats && col.streams;
                }
                top = Math.max(top, col.top);
                roof = Math.min(roof, col.roof);
                water = Math.max(water, col.water);
                if (col.harm) bad = Math.max(bad, col.top);
                end |= col.end;
                gone |= col.gone;
                borders[0] |= col.linesX;
                borders[1] |= col.linesZ;
            }
        }
        harm = bad != Floors.NONE && bad > top - HARM_NEAR;
        return true;
    }

    /** Whether something there fills only a part of its column, so that a body may stand beside it. */
    boolean parts() {
        return borders[0] != 1 || borders[1] != 1;
    }

    /** Whether the body can stand on what was found last. */
    boolean stands() {
        return fits() && !harm && (adrift || going.dives || !sinks());
    }

    /** Whether the water there is deeper than it wades. */
    boolean sinks() {
        return top != Floors.NONE && water - top > going.wade;
    }

    /** The same, whether it does harm or not. */
    private boolean fits() {
        return top != Floors.NONE && roof - top >= going.low;
    }

    private static int floor(final double v) {
        return (int) Math.floor(v);
    }

    /**
     * Along a line from where it stands.
     *
     * @param from    the ground it stands on
     * @param footing whether every limb must find a foothold all the way
     * @return the ticks it takes, those in water too deep for it counted {@link Going#deep} times, or NaN where it cannot go (or a cube is missing: {@link #wants})
     */
    double go(final double ax, final double az, final int from, final double bx, final double bz, final boolean footing) {
        final double gap = Math.hypot(bx - ax, bz - az);
        y = from;
        came = 0;
        reaches = Double.MAX_VALUE;
        lifts = Floors.NONE;
        least = Floors.SKY;
        if (!(gap < 1e6)) return Double.NaN; // nowhere, or no number at all
        n = Math.max(1, (int) Math.ceil(gap * FINE - HAIR));
        if (ground.length <= n) {
            ground = new int[n + 256];
            room = new int[n + 256];
            how = new byte[n + 256];
            deep = new boolean[n + 256];
            steep = new boolean[n + 256];
        }
        if (!under(ax, az, from + going.step, 2 * going.step, going.tall + going.step)) return Double.NaN;
        if (top == Floors.NONE || roof - top < going.low) return Double.NaN;
        ground[0] = top;
        room[0] = roof - top;
        how[0] = goes();
        y = top;
        if (gap < HAIR) {
            n = 0;
            least = room[0];
            return 0;
        }
        final double ux = (bx - ax) / gap;
        final double uz = (bz - az) / gap;
        for (int e = 0; e < 4; e++) {
            goes[e] = (e & 1) == 0 ? ux : uz;
            next(e);
        }
        final boolean limbs = footing && !going.body.limbs.isEmpty();
        boolean in = inside || edge != null && edge.near(ax, top / 16.0, az); // from outside it may go anywhere, and once in it stays
        boolean above = in && edge.lets(ax, top / 16.0, az, 0, hint); // and so with its floor, once it has been inside the edge as well
        double flees = harm ? FLEES : -1;
        int seen = roof - top;
        double passed = 0;
        for (int i = 1; i <= n; i++) {
            final double here = i == n ? gap : gap / n * i;
            // what is under it changes only where one of its edges comes to a border: none of those is passed over
            while (true) {
                final double at = Math.min(Math.min(until[0], until[1]), Math.min(until[2], until[3]));
                if (!(at <= here - HAIR / 2)) break;
                for (int e = 0; e < 4; e++) moves(e, at);
                if (!comes()) return Double.NaN;
                if (sinks() && !adrift && !going.dives) {
                    deeper |= going.draft == 0;
                    return Double.NaN;
                }
                if (y > reach && !floats) {
                    if (lifts == Floors.NONE) lifts = y;
                    reaches = Math.min(reaches, Math.max(at - SHY, (passed + at) / 2));
                }
                passed = at;
                if (!harm) flees = -1;
                else if (at > flees) return Double.NaN;
                seen = Math.min(seen, held);
                for (int e = 0; e < 4; e++) next(e);
            }
            ground[i] = y;
            room[i] = seen;
            how[i] = goes();
            deep[i] = sinks() || floats && streams;
            least = Math.min(least, seen);
            seen = roof - y;
            if (limbs && !holds(ax + ux * here, az + uz * here, y, ux, uz)) return Double.NaN;
            if (edge != null) {
                final double px = ax + ux * here;
                final double pz = az + uz * here;
                if (edge.near(px, y / 16.0, pz)) in = true;
                else if (in && strays(ax + ux * came, az + uz * came, px, y, pz)) {
                    out = true;
                    return Double.NaN;
                }
                if (edge.lets(px, y / 16.0, pz, 0, hint)) above |= in;
                else if (above) {
                    out = true;
                    return Double.NaN;
                }
            }
            came = here;
        }
        markSteep(gap / n);
        double ticks = 0;
        for (int i = 1; i <= n; i++) ticks += gap / n / going.speed(room[i], steep[i], how[i]) * (deep[i] ? going.deep : 1);
        return ticks;
    }

    /** How it goes where it is now. */
    private byte goes() {
        return floats ? Going.AFLOAT : water > top ? Going.WET : Going.DRY;
    }

    /** How fast it goes where nothing is in its way: over land, or over water where it floated as the last line began and as it ended. */
    double open() {
        return n > 0 && how[1] == Going.AFLOAT && how[n] == Going.AFLOAT ? going.speed * going.body.swim.share() : going.speed;
    }

    /** Whether one that has been inside the edge of its land leaves it by going on from over one spot to a point: {@link Area#strays}. A stride may lift it over the edge. */
    boolean strays(final double fromX, final double fromZ, final double px, final int height, final double pz) {
        return edge.strays(fromX, fromZ, px, height / 16.0, pz, going.step / 16.0 + HAIR);
    }

    /** Finds the next border an edge comes to. */
    private void next(final int e) {
        if (Math.abs(goes[e]) < 1e-9) {
            until[e] = Double.MAX_VALUE;
            return;
        }
        final int twice = borders[e & 1] | borders[e & 1] << 16;
        final int in = cells[e] & 15;
        final int border;
        if (goes[e] > 0) {
            border = cells[e] + 1 + Integer.numberOfTrailingZeros(twice >>> in + 1);
            then[e] = border;
        } else {
            border = cells[e] - Integer.numberOfLeadingZeros(twice << 15 - in);
            then[e] = border - 1;
        }
        until[e] = ((double) border / Floors.BLOCK - began[e]) / goes[e];
    }

    /** An edge goes on to so many blocks along the line, over the border it comes to there, and never back. */
    private void moves(final int e, final double at) {
        if (until[e] == Double.MAX_VALUE) return;
        final int in = floor((began[e] + goes[e] * (at + HAIR / 2)) * Floors.BLOCK);
        final int by = until[e] < at + HAIR ? then[e] : cells[e];
        cells[e] = goes[e] > 0 ? Math.max(by, in) : Math.min(by, in);
    }

    /** The least room as it came onto what it stands on now. */
    private int held;

    /** Its box comes onto other land: whether it can, a stride up or down; then it stands there. */
    private boolean comes() {
        final int over = roof;
        if (!here(y + going.step, 2 * going.step, going.tall + going.step) || !fits()) return false;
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
    void legs(final double ax, final double az, final double bx, final double bz, final List<Leg> out) {
        final double[] pace = new double[n + 1];
        for (int i = 1; i <= n; i++) pace[i] = going.speed(room[i], steep[i], how[i]);
        while (slows(pace)) { // until no fast stretch is too short
        }
        final double part = Math.hypot(bx - ax, bz - az) / n;
        int begins = 0;
        int low = Floors.SKY;
        for (int i = 1; i <= n; i++) {
            low = Math.min(low, room[i]);
            if (i < n && pace[i + 1] == pace[i] && how[i + 1] == how[i]) continue;
            final double s = (double) begins / n;
            final double t = (double) i / n;
            out.add(new Leg(how[i] == Going.WET ? going.wades : how[i] == Going.AFLOAT ? going.swims : going.walks, ax + (bx - ax) * s, ground[begins] / 16.0, az + (bz - az) * s, ax + (bx - ax) * t, ground[i] / 16.0, az + (bz - az) * t, pace[i], part * (i - begins) / pace[i], low >= Floors.SKY / 2 ? 999 : low / 16.0, Arrays.copyOfRange(ground, begins, i + 1)));
            begins = i;
            low = Floors.SKY;
        }
    }

    /** A stretch too short to speed up in is gone as slowly as the faster of its slower neighbours. Whether there was one. */
    private boolean slows(final double[] pace) {
        boolean any = false;
        for (int a = 1, b; a <= n; a = b + 1) {
            b = a;
            while (b < n && pace[b + 1] == pace[a] && how[b + 1] == how[a]) b++;
            if (b - a + 1 >= SHORT) continue;
            final int before = a > 1 && pace[a - 1] < pace[a] ? a - 1 : 0;
            final int after = b < n && pace[b + 1] < pace[a] ? b + 1 : 0;
            if (before + after == 0) continue;
            final int as = pace[before] >= pace[after] ? before : after; // pace[0] is 0
            Arrays.fill(pace, a, b + 1, pace[as]);
            Arrays.fill(how, a, b + 1, how[as]);
            any = true;
        }
        return any;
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
        return col.top != Floors.NONE && !col.harm && col.roof - col.top >= HARM_NEAR;
    }
}
