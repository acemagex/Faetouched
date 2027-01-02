package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** A body as it may go now: the ways and the paces it is allowed, in the numbers a search counts with. */
final class Going {
    final Body body;
    final List<Way> near = new ArrayList<>();
    final List<Way> dear = new ArrayList<>();
    /** Its fastest pace, in blocks a tick, and the pace on steep ground. */
    final double speed;
    final double steep;
    /** The room it needs at the least, and the room its highest box takes, in sixteenths. */
    final int low;
    final int tall;
    final int step;
    /** How deep it wades, in sixteenths: 0 where it does not. */
    final int wade;
    final double wadeShare;
    /** The deepest step off an edge, in sixteenths. */
    final int drop;
    /** The highest ledge it jumps up, in sixteenths; 0 for none. */
    final int jump;
    /** Whether it goes through water deeper than it wades as through any other; and how many times as long as in shallow water that counts, for others on their way out of it. */
    final boolean dives;
    final double deep;
    /** Off an edge it sinks through so much water besides, in sixteenths: that harms nobody. 0 for one that does not go along the bottom. */
    final int fathoms;
    /** The highest ledge it climbs, in sixteenths. */
    final int climb;
    /** The body's ways over dry ground and through water; the last two null for one that does not swim, or not under water. */
    final Way walks;
    final Way wades;
    final Way swims;
    final Way dips;
    /** How deep it lies in the water as it floats, in sixteenths: 0 for one that does not swim. Shallower water it wades. */
    final int draft;
    /** How high over where it floats it comes out at a bank, in sixteenths. */
    final int out;
    /** What a tick in running water, or among bubbles, counts for one that swims; and what one under water does for one that must come up to breathe. Placeholders. */
    static final double STREAMS = 2;
    private static final double DIPS = 2;
    final double dipsFor;
    /** So long it stays under water at the most, as that counts; without end for one that breathes there. */
    final double breath;
    /** How it moves: on dry ground, wading, swimming. */
    static final byte DRY = 0;
    static final byte WET = 1;
    static final byte AFLOAT = 2;
    /** The land that none of its ways leads out of, or null; and the part of it that they keep to where they can, and always end in. */
    final Area edge;
    final Area area;
    /** That part lies so many blocks inside the edge, for what a body swings out as it turns, and for a push. */
    private static final double INSIDE = 2;
    private final double[] speeds;
    private final int[] highs;

    /** @param ways those allowed, null for all it has; @param top the fastest pace allowed, null for its fastest */
    Going(final Body body, final Set<String> ways, final String top) {
        this(body, ways, top, null);
    }

    /** @param edge the land it keeps to, null for one that goes anywhere */
    Going(final Body body, final Set<String> ways, final String top, final Area edge) {
        this.body = body;
        this.edge = edge;
        area = edge == null ? null : edge.inside(INSIDE);
        int n = body.paces.size();
        if (top != null) {
            n = 0;
            while (n < body.paces.size() && !body.paces.get(n).name().equals(top)) n++;
            if (++n > body.paces.size()) throw new IllegalArgumentException(body.name + " has no pace " + top);
        }
        speeds = new double[n];
        highs = new int[n];
        int least = Integer.MAX_VALUE;
        int most = 0;
        for (int i = 0; i < n; i++) {
            speeds[i] = body.paces.get(i).speed();
            highs[i] = units(body.paces.get(i).high());
            least = Math.min(least, highs[i]);
            most = Math.max(most, highs[i]);
        }
        low = least;
        tall = most;
        speed = speeds[n - 1];
        steep = Math.min(speed, body.steepPace);
        step = units(body.step);
        int depth = 0;
        int deep = 0;
        int high = 0;
        int hands = 0;
        double share = 1;
        Way dry = null;
        Way wet = null;
        Way floats = null;
        Way sinks = null;
        for (final Way w : body.ways) {
            if (w instanceof Ways.Walk) dry = w;
            if (w instanceof Ways.Wade) wet = w;
            if (ways != null && !ways.contains(w.name)) continue;
            (w.dear ? dear : near).add(w);
            if (w instanceof Ways.Swim) floats = w;
            if (w instanceof Ways.Under) sinks = w;
            if (w instanceof Ways.Wade water) {
                depth = units(water.deep);
                share = water.share;
            }
            if (w instanceof Ways.Drop d) deep = Math.max(deep, d.most);
            if (w instanceof Ways.Jump j) high = Math.max(high, j.most);
            if (w instanceof Ways.Climb c) hands = Math.max(hands, c.up);
        }
        walks = dry;
        wades = wet;
        swims = floats;
        final int lies = floats == null ? 0 : Math.max(1, Math.min(units(body.swim.draft()), least));
        draft = lies > 0 && lies % Floors.BLOCK == 0 ? lies - 1 : lies; // by that Under tells the surface from the places beneath it
        if (floats == null && sinks != null) near.remove(sinks);
        dips = floats == null ? null : sinks;
        out = floats == null ? 0 : draft + Ways.Jump.high(body.swim.out());
        wade = floats == null ? depth : draft;
        drop = deep;
        jump = high;
        climb = hands;
        wadeShare = share;
        dives = body.dives > 0 && wet != null && near.contains(wet);
        this.deep = dives ? body.dives : draft > 0 ? STREAMS : Sweep.SINKS;
        dipsFor = dips != null && body.swim.under() < Double.MAX_VALUE ? DIPS : 1;
        breath = dips == null ? 0 : body.swim.under() * dipsFor;
        fathoms = dives && drop > 0 ? Body.DEEP * Floors.BLOCK : 0;
    }

    /** What decides where it can come to; null for a body that does more than walk, wade, step off and jump: what those moves read of the land is not told, and the dear ones lead only nearer to a goal. */
    Reach.Kind kind() {
        if (!dear.isEmpty()) return null;
        for (final Way w : near) if (!(w instanceof Ways.Walk || w instanceof Ways.Wade || w instanceof Ways.Swim || w instanceof Ways.Under || w instanceof Ways.Drop || w instanceof Ways.Jump)) return null;
        final boolean holds = breath > 0 && breath < Double.MAX_VALUE; // how fast it swims says how far its breath takes it
        return new Reach.Kind(body.wide, low, step, dives ? Integer.MAX_VALUE : wade, draft, out, breath, holds ? speed(low, false, AFLOAT) : 0, holds ? body.swim.up() : 0, holds ? body.swim.down() : 0, drop, jump, jump > 0 ? tall : 0, near.contains(walks), body.limbs, edge, edge == null ? 0 : edge.unread());
    }

    /** How it moves on a leg of that way. */
    byte how(final Way way) {
        return way instanceof Ways.Wade ? WET : way instanceof Ways.Swim || way instanceof Ways.Under ? AFLOAT : DRY;
    }

    /** Ticks to swim so far to the side and so far up, less than 0 for down, at once. */
    double swims(final double flat, final double up) {
        return Math.max(flat / speed(low, false, AFLOAT), up > 0 ? up / body.swim.up() : -up / body.swim.down());
    }

    /** How many of the body's paces it may go now, from the slowest. */
    int paces() {
        return speeds.length;
    }

    /** Blocks to sixteenths, rounded up: a box needs all of its last one. */
    static int units(final double blocks) {
        return (int) Math.ceil(blocks * Floors.BLOCK - 1e-6);
    }

    /** The fastest it goes under a roof so high: in the box of the pace, or bent down in its lowest box. */
    double speed(final int room, final boolean isSteep, final boolean wet) {
        return speed(room, isSteep, wet ? WET : DRY);
    }

    /** The same on dry ground, wading or swimming. */
    double speed(final int room, final boolean isSteep, final byte how) {
        double best = 0;
        if (room >= tall) best = speed;
        else for (int i = 0; i < speeds.length; i++) if (highs[i] <= room) best = speeds[i];
        if (isSteep) best = Math.min(best, steep);
        return how == DRY ? best : how == WET ? best * wadeShare : best * body.swim.share();
    }
}
