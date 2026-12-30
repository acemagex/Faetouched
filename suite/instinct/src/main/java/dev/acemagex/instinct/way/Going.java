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
    /** The body's ways over dry ground and through water. */
    final Way walks;
    final Way wades;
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
        for (final Way w : body.ways) {
            if (w instanceof Ways.Walk) dry = w;
            if (w instanceof Ways.Wade) wet = w;
            if (ways != null && !ways.contains(w.name)) continue;
            (w.dear ? dear : near).add(w);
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
        wade = depth;
        drop = deep;
        jump = high;
        climb = hands;
        wadeShare = share;
        dives = body.dives > 0 && wet != null && near.contains(wet);
        this.deep = dives ? body.dives : Sweep.SINKS;
        fathoms = dives && drop > 0 ? Body.DEEP * Floors.BLOCK : 0;
    }

    /** What decides where it can come to; null for a body that does more than walk, wade, step off and jump: what those moves read of the land is not told, and the dear ones lead only nearer to a goal. */
    Reach.Kind kind() {
        if (!dear.isEmpty()) return null;
        for (final Way w : near) if (!(w instanceof Ways.Walk || w instanceof Ways.Wade || w instanceof Ways.Drop || w instanceof Ways.Jump)) return null;
        return new Reach.Kind(body.wide, low, step, dives ? Integer.MAX_VALUE : wade, drop, jump, jump > 0 ? tall : 0, near.contains(walks), body.limbs, edge, edge == null ? 0 : edge.unread());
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
        double best = 0;
        if (room >= tall) best = speed;
        else for (int i = 0; i < speeds.length; i++) if (highs[i] <= room) best = speeds[i];
        if (isSteep) best = Math.min(best, steep);
        return wet ? best * wadeShare : best;
    }
}
