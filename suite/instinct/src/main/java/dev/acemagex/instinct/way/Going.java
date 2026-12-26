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
    /** The body's ways over dry ground and through water. */
    final Way walks;
    final Way wades;
    /** The land that its ways keep to, or null. */
    final Area area;
    /** Ways keep so many blocks inside the edge of an area, for what a body swings out as it turns, and for a push. */
    private static final double INSIDE = 2;
    private final double[] speeds;
    private final int[] highs;

    /** @param ways those allowed, null for all it has; @param top the fastest pace allowed, null for its fastest */
    Going(final Body body, final Set<String> ways, final String top) {
        this(body, ways, top, null);
    }

    /** For ways that begin at a place, and keep to an area; null for one that has none. */
    Going(final Body body, final Set<String> ways, final String top, final Area area, final double x, final double y, final double z) {
        this(body, ways, top, area == null ? null : area.keeps(x, y, z, INSIDE));
    }

    private Going(final Body body, final Set<String> ways, final String top, final Area area) {
        this.body = body;
        this.area = area;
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
        }
        walks = dry;
        wades = wet;
        wade = depth;
        wadeShare = share;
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
