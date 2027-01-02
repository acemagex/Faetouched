package dev.acemagex.instinct.way;

import java.util.Arrays;

/**
 * The place a {@link Looker} looks from, for the ways of going: where it is, what the land about it is like, and {@link #offer}. A place is
 * a point of the block grid where the body's box covers whole columns: a corner for a body two wide, a middle for one or three.
 */
public final class Here {
    /** The eight ways about, round from the east; every second one goes slantwise. */
    static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
    static final int[] DZ = {0, 1, 1, 1, 0, -1, -1, -1};
    /** What it pays more, where its box fits and its arms do not. */
    private static final double TIGHT = 0.25;
    /** What it pays more for each tick that it goes on through what harms, to get out of it. */
    private static final double HURTS = 9;
    /** No step is longer over the ground, in blocks. */
    private static final double STEP = 1.5;
    /** No ground to stand on. */
    public static final int NOWHERE = Integer.MIN_VALUE;
    /** So much lower than the rest, in sixteenths, ground still counts as level. */
    private static final int LEVEL = 8;
    private static final double HAIR = 1e-6;
    /** So many blocks under the surface it looks whether the water goes on beneath what cuts that short. A placeholder. */
    static final int DIPS = 3;

    /** The place. y is in sixteenths of a block. */
    public int x;
    public int y;
    public int z;
    /** Whether this is where the route begins, so that it needs no run-up. */
    public boolean first;
    /** The body, and columns that its box covers in a row. */
    public final Body body;
    public final int cells;

    final Going going;
    final Sweep sweep;
    private final Looker looker;
    /** From a place to the least column under it. */
    private final int back;
    private final double off;
    private final int span;
    private final int[][] through = new int[8][];
    private final int[][] into = new int[8][];
    private final int[] own;
    private final int[] top;
    private final int[] roof;
    private final int[] water;
    private final boolean[] harm;
    private final boolean[] odd;
    private final boolean[] afloat;
    private final boolean[] streams;
    private final Floors.Column col = new Floors.Column();
    /** For one that swims: what each column about it is to its box as that goes from one height to another, and which those were. */
    private final byte[] depth;
    private int depthAt;
    private int depthTo;

    /** For each way about: the highest ground on it, the ground at its end, the least room, how deep the water is, and how high it stands at the end; {@code shut} where it cannot be gone at all. */
    final int[] over = new int[8];
    final int[] to = new int[8];
    final int[] room = new int[8];
    final int[] wet = new int[8];
    private final int[] lake = new int[8];
    final boolean[] shut = new boolean[8];
    /** Whether that way it floats, all of the step or its end; and whether the water it floats on runs. */
    final boolean[] swims = new boolean[8];
    private final boolean[] runs = new boolean[8];
    /** Whether that way it is still in what harms: only where it stands in it already. */
    private final boolean[] hurts = new boolean[8];
    private boolean harmed;
    /** How high the water stands that it is in, no higher than was read: {@link #surface}; whether it stands in any, and in some deeper than it wades. */
    private int sea;
    boolean soaked;
    boolean sunk;
    /** Whether it floats here; and whether it is under water here, as one that swims: then no way leads on from it but that. */
    boolean floats;
    boolean dived;
    /** Whether it ever read farther down through water, or up in it, than about its box. */
    boolean fathomed;
    /** What a tight place adds to each step out of it, as a share. */
    double tight;
    /** The ways about that have been gone, a bit each: where one is missing, going on foot is cut short. */
    private int gone;
    /** Whether it is inside the edge of its land, or was only lifted over it; and whether it is so near to that, and to its floor, that a step may lead through there. */
    private boolean in;
    private boolean beside;
    private boolean low;
    /** The way being asked, and the place's number in the search. */
    private Way asked;
    private int from;

    Here(final Looker looker, final Sweep sweep) {
        this.looker = looker;
        this.sweep = sweep;
        going = sweep.going;
        body = going.body;
        cells = body.cells();
        back = cells / 2;
        off = cells % 2 == 0 ? 0 : 0.5;
        span = cells + 2;
        final int all = span * span;
        top = new int[all];
        roof = new int[all];
        water = new int[all];
        harm = new boolean[all];
        odd = new boolean[all];
        afloat = new boolean[all];
        streams = new boolean[all];
        depth = new byte[going.dips == null ? 0 : all];
        col.draft = going.draft;
        own = columns(1, 1, cells, cells);
        for (int d = 0; d < 8; d++) {
            final int x0 = 1 + Math.min(0, DX[d]);
            final int z0 = 1 + Math.min(0, DZ[d]);
            through[d] = columns(x0, z0, cells + Math.abs(DX[d]), cells + Math.abs(DZ[d]));
            into[d] = columns(1 + DX[d], 1 + DZ[d], cells, cells);
        }
    }

    private int[] columns(final int x0, final int z0, final int wide, final int deep) {
        final int[] out = new int[wide * deep];
        for (int k = 0; k < deep; k++) for (int i = 0; i < wide; i++) out[k * wide + i] = (z0 + k) * span + x0 + i;
        return out;
    }

    /** The middle of the body's box at a place. */
    double middle(final int place) {
        return place + off;
    }

    /** Reads the land about a place; false where a cube is missing. */
    boolean at(final int px, final int py, final int pz, final int number, final boolean isFirst) {
        x = px;
        y = py;
        z = pz;
        from = number;
        first = isFirst;
        gone = 0;
        final double left = sweep.edge == null ? -Double.MAX_VALUE : sweep.edge.left(middle(px), py / 16.0, middle(pz));
        in = sweep.inside || left >= 0;
        beside = Math.abs(left) < STEP + going.step / 16.0;
        low = sweep.edge != null && sweep.edge.land() != null && !same(py - Math.max(going.step, going.drop), py + going.step);
        final int deep = going.step + Math.max(going.step, going.drop) + going.draft;
        final Floors land = sweep.land;
        depthAt = Floors.NONE;
        floats = false;
        dived = false;
        final boolean swimmer = going.draft > 0;
        boolean any = false;
        for (int k = 0, i = 0; k < span; k++) {
            for (int j = 0; j < span; j++, i++) {
                sweep.looks++;
                if (!land.column(px - back - 1 + j, pz - back - 1 + k, py + going.step, deep, going.tall, null, col)) {
                    sweep.wants = col.wants;
                    return false;
                }
                if (going.fathoms > 0 && col.top == Floors.NONE && !col.end && col.water >= py - going.drop) { // it falls into water there: on, down to the bottom
                    sweep.looks++;
                    fathomed = true;
                    if (!land.column(px - back - 1 + j, pz - back - 1 + k, py + going.step, deep + going.fathoms, going.tall, null, col)) {
                        sweep.wants = col.wants;
                        return false;
                    }
                    if (col.bed - col.top > going.drop) col.top = Floors.NONE; // with more air under that water than it may fall
                }
                if (swimmer) {
                    if (i == own[0] && col.water - py > going.draft) return dives();
                    any |= afloat[i] = col.floats;
                    streams[i] = col.floats && col.streams;
                }
                top[i] = col.top;
                roof[i] = col.roof;
                water[i] = col.water;
                harm[i] = col.harm;
                odd[i] = col.odd;
                if (col.end) looker.ends(col.gone);
            }
        }
        harmed = false;
        sea = Floors.NONE;
        for (final int i : own) {
            harmed |= harm[i] && top[i] > y - 8;
            sea = Math.max(sea, water[i]);
        }
        soaked = sea > y;
        sunk = sea - y > going.wade;
        for (int d = 0; d < 8; d++) step(d);
        if (swimmer) floats(any);
        tight = 0;
        if (body.side > cells / 2.0) {
            for (int i = 0; i < roof.length && tight == 0; i++) if (roof[i] < py + going.low) tight = TIGHT;
        }
        return sweep.wants < 0;
    }

    /** Whether it floats here, and on which steps, if there is any water about that it floats on. */
    private void floats(final boolean any) {
        floats = any && highest(own) && soaked;
        for (int d = 0; d < 8; d++) {
            if (any && !shut[d]) swims(d);
            else swims[d] = runs[d] = false;
        }
    }

    /** Here it is under water, and cannot stand. */
    private boolean dives() {
        dived = true;
        soaked = true;
        sunk = true;
        harmed = false;
        tight = 0;
        for (int d = 0; d < 8; d++) {
            shut[d] = true;
            swims[d] = runs[d] = hurts[d] = false;
            wet[d] = 0;
        }
        return true;
    }

    /** Whether the highest of those columns is one that it floats in, and no ground as high. */
    private boolean highest(final int[] columns) {
        int high = Floors.NONE;
        boolean is = false;
        for (final int i : columns) {
            is = top[i] > high ? afloat[i] : is && (top[i] < high || afloat[i]);
            high = Math.max(high, top[i]);
        }
        return is;
    }

    /** Whether it floats on a step that way, and on what. */
    private void swims(final int d) {
        swims[d] = highest(through[d]) || highest(into[d]);
        runs[d] = false;
        if (swims[d]) for (final int i : into[d]) runs[d] |= streams[i];
    }

    /** One step that way: up onto the highest thing it comes over, on, and down onto what it stands on then. */
    private void step(final int d) {
        int high = Floors.NONE;
        int low = Floors.SKY;
        int bad = Floors.NONE;
        int deepAt = Floors.NONE;
        boolean parts = false;
        for (final int i : through[d]) {
            high = Math.max(high, top[i]);
            low = Math.min(low, roof[i]);
            deepAt = Math.max(deepAt, water[i]);
            if (harm[i]) bad = Math.max(bad, top[i]);
            parts |= odd[i];
        }
        if (parts) { // things that fill only a part of their column: its real box decides
            shut[d] = Double.isNaN(sweep.go(middle(x), middle(z), y, middle(x + DX[d]), middle(z + DZ[d]), false));
            over[d] = y;
            to[d] = sweep.y;
            room[d] = sweep.least;
            wet[d] = Math.max(0, sweep.water - sweep.y);
            lake[d] = sweep.water;
            hurts[d] = sweep.harm;
            return;
        }
        int ends = Floors.NONE;
        int badEnd = Floors.NONE;
        int deepEnd = Floors.NONE;
        for (final int i : into[d]) {
            ends = Math.max(ends, top[i]);
            deepEnd = Math.max(deepEnd, water[i]);
            if (harm[i]) badEnd = Math.max(badEnd, top[i]);
        }
        over[d] = high;
        to[d] = ends;
        room[d] = low - high;
        wet[d] = Math.max(0, Math.max(deepAt - high, deepEnd - ends));
        lake[d] = deepEnd;
        hurts[d] = badEnd > ends - 8;
        // out of what harms it may go through that, but never into it
        shut[d] = ends == Floors.NONE || low - high < going.low || !harmed && (bad > high - 8 || hurts[d]);
    }

    void ask(final Way way) {
        if ((floats || dived) && !way.wet()) return;
        asked = way;
        way.look(this);
    }

    /** Whether going on foot is cut short that way. */
    public boolean cut(final int d) {
        return (gone & 1 << d) == 0;
    }

    boolean cut() {
        return gone != 255;
    }

    /** Blocks it goes in one step that way. */
    static double far(final int d) {
        return (d & 1) == 0 ? 1 : Math.sqrt(2);
    }

    /** Whether water keeps it from a step: it is deeper than it wades, and it neither goes along the bottom nor is on its way out of such water. */
    boolean sinks(final int d) {
        if (wet[d] <= going.wade || sweep.adrift || going.dives) return false;
        sweep.deeper |= going.draft == 0;
        return true;
    }

    /** How far it falls through the air on a step down that way: one that goes along the bottom, or floats there, no farther than to the water. */
    int falls(final int d) {
        return over[d] - (going.fathoms > 0 || swims[d] ? Math.max(to[d], lake[d]) : to[d]);
    }

    // ---- under water ----

    /**
     * Offers the places about it under water, if it is there or may go there from the surface. They lie at whole blocks, so that its box
     * fits wherever there is room for it between floor and roof; the one over the highest of them is where it floats.
     */
    void dips() {
        if (going.dips == null || !dived && (!floats || !looker.sunken() && !beneath())) return;
        final double side = going.dipsFor / going.speed(going.low, false, Going.AFLOAT);
        for (int d = 0; d < 8 && dived; d++) dips(x + DX[d], y, z + DZ[d], wets(through[d], y, 0), far(d) * side, false);
        if (dived) {
            int up = (y & -Floors.BLOCK) + Floors.BLOCK;
            int is = wets(own, y, up - y);
            if (is == Depths.SHUT) {
                up = sweep.depths().surface(middle(x), middle(z), y);
                if (sweep.depths().wants >= 0) sweep.wants = sweep.depths().wants;
                is = up == Floors.NONE || up <= y || up - y >= Floors.BLOCK ? Depths.SHUT : wets(own, y, up - y);
            }
            dips(x, up, z, is, (up - y) / 16.0 / body.swim.up() * going.dipsFor, true);
        }
        final int down = under(y);
        dips(x, down, z, wets(own, down, y - down), (y - down) / 16.0 / body.swim.down() * going.dipsFor, false);
    }

    /** The next whole block beneath a height. */
    private static int under(final int height) {
        return (height + Floors.BLOCK - 1 & -Floors.BLOCK) - Floors.BLOCK;
    }

    /** Offers one of them: no longer under water than it has breath for, but for the way up. */
    private void dips(final int px, final int py, final int pz, final int is, final double ticks, final boolean up) {
        if (is < Depths.OPEN || sweep.wants >= 0 || !up && looker.spent(from) + ticks > going.breath) return;
        looker.offer(from, asked, px, py, pz, is == Depths.RUNS ? ticks * Going.STREAMS : ticks, 0);
    }

    /** What those columns are to its box as its feet go from a height to one so much higher: the worst of them, as {@link Depths#column} says it; 0 where a cube is missing. */
    private int wets(final int[] columns, final int height, final int rise) {
        if (height != depthAt || rise != depthTo) {
            depthAt = height;
            depthTo = rise;
            Arrays.fill(depth, (byte) 0);
        }
        int is = Depths.OPEN;
        for (final int i : columns) {
            if (depth[i] == 0) {
                sweep.looks++;
                depth[i] = (byte) sweep.depths().column(x - back - 1 + i % span, z - back - 1 + i / span, height, rise);
                if (depth[i] == 0) {
                    sweep.wants = sweep.depths().wants;
                    return 0;
                }
            }
            if (depth[i] == Depths.SHUT) return Depths.SHUT;
            is = Math.max(is, depth[i]);
        }
        return is;
    }

    /** Whether the surface is cut short here on some side, and the water goes on beneath what does that, no more than some blocks down. */
    private boolean beneath() {
        if (!cut()) return false;
        for (int k = 0, height = y; k < DIPS; k++) {
            final int down = under(height);
            if (wets(own, down, height - down) < Depths.OPEN) return false;
            for (int d = 0; d < 8; d++) {
                if (cut(d) && wets(through[d], down, 0) >= Depths.OPEN) return true;
                if (sweep.wants >= 0) return false;
            }
            height = down;
        }
        return false;
    }

    /** How high the water stands that it is in: over what was read about its box too, a cube at a time. */
    int surface() {
        fathomed = true;
        while (sea % Floors.CUBE == 0 && sea - y < Body.DEEP * Floors.BLOCK) {
            int on = sea;
            for (final int i : own) {
                if (water[i] != sea) continue;
                sweep.looks++;
                if (!sweep.land.column(x - back - 1 + i % span, z - back - 1 + i / span, sea, 0, Floors.CUBE - 1, null, col)) {
                    sweep.wants = col.wants;
                    return sea;
                }
                if (col.water > sea && col.bed <= sea) on = Math.max(on, water[i] = col.water);
            }
            if (on == sea) break;
            sea = on;
        }
        return sea;
    }

    /** A step on foot, one of the eight ways about. */
    void go(final int d, final double ticks) {
        gone |= 1 << d;
        if ((beside || low) && strays(d)) return;
        final double counts = sunk || wet[d] > going.wade || runs[d] ? ticks * going.deep : ticks;
        looker.offer(from, asked, x + DX[d], to[d], z + DZ[d], counts, counts * (tight + (hurts[d] ? HURTS : 0)));
    }

    /** Whether a step leads out of its land on its way, though it ends inside: level first and then up, over something high, or down from there. */
    private boolean strays(final int d) {
        final double mx = middle(x);
        final double mz = middle(z);
        final double px = middle(x + DX[d]);
        final double pz = middle(z + DZ[d]);
        if (!asked.foot) return leaves(mx, mz, px, over[d], pz);
        final Area edge = sweep.edge;
        final double least = Math.min(y, to[d]) / 16.0;
        final double high = over[d] / 16.0;
        // the land is a ball: where all corners of what the step may go through lie in it, the step does
        final boolean whole = !beside || in && edge.near(px, high, pz) && edge.near(mx, high, mz) && edge.near(mx, least, mz) && edge.near(px, least, pz);
        if (whole && (!low || same(Math.min(y, to[d]), over[d]))) return false;
        return Double.isNaN(sweep.go(mx, mz, y, px, pz, false));
    }

    /** Whether its surface says the same of all that a step between two heights may touch. */
    private boolean same(final int least, final int most) {
        return sweep.edge.same(middle(x), middle(z), least / 16.0, most / 16.0, STEP, sweep.hint);
    }

    /** Whether it leaves the land it keeps to by going through the air from over one spot to a point. Never for one that is out of that already. */
    public boolean leaves(final double fromX, final double fromZ, final double mx, final int height, final double mz) {
        if (!in || !sweep.edge.strays(fromX, fromZ, mx, height / 16.0, mz, Double.MAX_VALUE)) return false;
        sweep.out = true;
        return true;
    }

    /** Offers a place that the way being asked leads to, and the ticks it takes there. It must be one where the body can stand. */
    public void offer(final int toX, final int toY, final int toZ, final double ticks) {
        looker.offer(from, asked, toX, toY, toZ, ticks, 0);
    }

    /** Whether going there in so many ticks would be any sooner than what is known: ask before looking whether it can be done. */
    public boolean sooner(final int toX, final int toY, final int toZ, final double ticks) {
        return looker.sooner(from, toX, toY, toZ, ticks);
    }

    /** The same from another place that it came by, and offered from there. */
    boolean sooner(final int start, final int toX, final int toY, final int toZ, final double ticks) {
        return looker.sooner(start, toX, toY, toZ, ticks);
    }

    void offer(final int start, final int toX, final int toY, final int toZ, final double ticks) {
        looker.offer(start, asked, toX, toY, toZ, ticks, 0);
    }

    /** The number of a place as high as this one, if it was looked at already; or less than 0. */
    int cameBy(final int px, final int pz) {
        return looker.cameBy(px, y, pz);
    }

    /** How much higher the ground lies right past what cuts it short that way: more than it climbs or steps, and no more than {@code most}; else 0. */
    int rises(final int d, final int most) {
        final int least = Math.max(going.step, going.climb);
        if (most <= least) return 0;
        final int ground = ground(x + DX[d] * cells, z + DZ[d] * cells, y + most, most - least);
        return ground == NOWHERE || ground - y <= least ? 0 : ground - y;
    }

    /** Whether a place lies nearer to where it is going than this one, or as near. */
    public boolean nearer(final int toX, final int toZ) {
        return looker.off(toX, toZ) <= looker.off(x, z);
    }

    /**
     * The ground at a place no higher than {@code limit}, if the body can stand on it; {@link #NOWHERE} if not, or if there is
     * none as deep as {@code down} below. Under water deeper than it wades it can only where it is in such water itself. Where a
     * thing fills only a part of its column it is what the box itself stands on in the middle of the place, as whoever goes there finds it.
     */
    public int ground(final int px, final int pz, final int limit, final int down) {
        if (!sweep.over(px - back, pz - back, px - back + cells - 1, pz - back + cells - 1, limit, down, going.tall, null)) return NOWHERE;
        if (sweep.parts() && !sweep.under(middle(px), middle(pz), limit, down, going.tall)) return NOWHERE;
        if (!sweep.stands() || limit - sweep.top > down || sweep.sinks() && !sunk || sweep.floats && !asked.wet()) return NOWHERE;
        return sweep.top;
    }

    /** Just under what {@link #ground} last found on top: ask from there for the ground beneath it. */
    public int below() {
        return sweep.top == Floors.NONE ? NOWHERE : sweep.top - 1;
    }

    /** Whether the box, {@code tall} high with its feet at {@code height}, can go straight from this place to one along an axis with nothing in it. */
    public boolean clear(final int px, final int pz, final int height, final int tall) {
        return sweep.over(Math.min(x, px) - back, Math.min(z, pz) - back, Math.max(x, px) - back + cells - 1, Math.max(z, pz) - back + cells - 1, height, 0, tall, null) && sweep.roof - height >= tall;
    }

    /** Whether nothing is over this place up to {@code height}, from the ground it stands on. */
    public boolean open(final int height) {
        return sweep.over(x - back, z - back, x - back + cells - 1, z - back + cells - 1, y, 0, height - y + going.tall, null) && sweep.roof >= height;
    }

    /** Whether the box is clear of everything in the middle of (mx, mz), {@code tall} high with its feet at {@code height}. */
    public boolean free(final double mx, final double mz, final int height, final int tall) {
        return sweep.under(mx, mz, height, 0, tall) && sweep.roof - height >= tall;
    }

    /** Whether the ground {@code round} blocks to every side of a point lies level at that height, dry and harmless, with {@code tall} free over it. */
    public boolean level(final double mx, final double mz, final double round, final int height, final int tall) {
        return level((int) Math.floor(mx - round + HAIR), (int) Math.floor(mz - round + HAIR), (int) Math.floor(mx + round - HAIR), (int) Math.floor(mz + round - HAIR), height, LEVEL, tall);
    }

    /** The same for whole columns, none of them more than {@code lower} beneath that height. */
    private boolean level(final int x0, final int z0, final int x1, final int z1, final int height, final int lower, final int tall) {
        for (int cz = z0; cz <= z1; cz++) {
            for (int cx = x0; cx <= x1; cx++) {
                sweep.looks++;
                if (!sweep.land.column(cx, cz, height, lower, tall, null, col)) {
                    sweep.wants = col.wants;
                    return false;
                }
                if (col.top == Floors.NONE || col.harm || col.water > col.top || col.roof - height < tall) return false;
            }
        }
        return true;
    }

    /**
     * Whether it stands level before a ledge that way, one of the four straight ones, whose top lies level too: {@code wide} blocks
     * along the edge and as many inwards, on some stretch before its box, with room for it up to there and over the edge, and for a
     * little step back: whoever plays the climb begins it where that wants to, not on a place of the grid.
     */
    boolean ledge(final int d, final int wide, final int height, final int tall) {
        if (!level(x - back, z - back, x - back + cells - 1, z - back + cells - 1, y, LEVEL, height - y + tall)) return false;
        final int more = Math.max(0, wide - cells);
        final int last = cells + more - 1;
        for (int s = -more; s <= 0; s++) {
            if (ledge(d, 0, 0, s, s + last, height, 0, tall) && ledge(d, 1, last, s, s + last, height, LEVEL, tall) && ledge(d, -cells - 1, -1, s, s + last, y, -1, height - y + tall)) return true;
        }
        return false;
    }

    /** Whether columns lie level: rows from its box inwards, 0 for the first one past it, and along the edge from its own first; only free where {@code lower} is less than 0. */
    private boolean ledge(final int d, final int from, final int to, final int a, final int b, final int height, final int lower, final int tall) {
        final boolean alongX = DX[d] == 0;
        final int first = (alongX ? z : x) - back;
        final boolean up = DX[d] + DZ[d] > 0;
        final int r0 = up ? first + cells + from : first - 1 - to;
        final int r1 = up ? first + cells + to : first - 1 - from;
        final int x0 = alongX ? x - back + a : r0;
        final int z0 = alongX ? r0 : z - back + a;
        final int x1 = alongX ? x - back + b : r1;
        final int z1 = alongX ? r1 : z - back + b;
        return lower < 0 ? sweep.over(x0, z0, x1, z1, height, 0, tall, null) && sweep.roof - height >= tall : level(x0, z0, x1, z1, height, lower, tall);
    }

    /** The same for whole columns, {@code round} blocks to every side of that point. */
    boolean free(final double mx, final double mz, final double round, final int height, final int tall) {
        return sweep.over((int) Math.floor(mx - round + HAIR), (int) Math.floor(mz - round + HAIR), (int) Math.floor(mx + round - HAIR), (int) Math.floor(mz + round - HAIR), height, 0, tall, null) && sweep.roof - height >= tall;
    }

    /** Whether it can run up to a place as high as this one in a straight line of so many blocks, along (ux, uz). */
    boolean runUp(final int px, final int pz, final double ux, final double uz, final double blocks) {
        final double bx = middle(px) - ux * blocks;
        final double bz = middle(pz) - uz * blocks;
        // from there backwards: what can be gone one way in a stride can be gone the other
        return !Double.isNaN(sweep.go(middle(px), middle(pz), y, bx, bz, false));
    }
}
