package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.List;

/**
 * Pulls a way straight: from each corner on it takes the farthest place that the body's whole box can go straight to, no slower
 * than the way it came by. One line at a time ({@link #next}), so that this too can wait for the next tick.
 */
final class Straight {
    /** A straight line may be so many ticks slower than what it stands in for: a rounding, no more. */
    private static final double SLOWER = 1;
    /** No line is longer than so many blocks, so that none costs more than this to look at, however wide the map. */
    private static final double LONGEST = 64;

    private final Sweep sweep;
    private final double[] x;
    private final int[] y;
    private final double[] z;
    private final Way[] ways;
    private final List<Leg> legs = new ArrayList<>();
    /** Ticks from the beginning to each place, by the way it came. */
    private final double[] until;
    /** Where the leg begins, and the place to try next: the farthest first, so the first that works is the one. */
    private int from;
    private int tries;
    /** Set while the leg from {@code from} is chosen and only to be written down. */
    private boolean chosen;
    /** Set once a step that could be gone when it was found cannot be gone any more: the route ends there. */
    private boolean changed;

    /**
     * @param x    the places it came by, with their ground in {@code y}; {@code ways[i]} leads from place i to the next
     * @param took the ticks of each step and move among them; on steep ground, of which the search knows nothing, it takes longer
     */
    Straight(final Sweep sweep, final double[] x, final int[] y, final double[] z, final Way[] ways, final double[] took) {
        this.sweep = sweep;
        this.x = x;
        this.y = y;
        this.z = z;
        this.ways = ways;
        until = new double[x.length];
        final Going g = sweep.going;
        final int rise = Going.units(g.body.steep.rise());
        final boolean[] slow = new boolean[ways.length];
        if (g.steep < g.speed) { // places in a stretch that rises or falls too much, as the sweep will find them
            double long0 = 0;
            for (int i = 0, back = 0; i < ways.length; i++) {
                long0 += far(i);
                while (long0 > g.body.steep.within() + 0.5) long0 -= far(back++);
                if (Math.abs(y[i + 1] - y[back]) >= rise) for (int k = i; k >= back && !slow[k]; k--) slow[k] = true;
            }
        }
        for (int i = 0; i < ways.length; i++) until[i + 1] = until[i] + (ways[i].foot ? Math.max(took[i], far(i) / g.speed(Floors.SKY, slow[i], g.how(ways[i]))) : took[i]);
        begin(0);
    }

    private double far(final int i) {
        return Math.hypot(x[i + 1] - x[i], z[i + 1] - z[i]);
    }

    boolean done() {
        return changed || from >= ways.length;
    }

    private void begin(final int at) {
        from = at;
        chosen = false;
        tries = at;
        final boolean dips = dips(at);
        while (tries < ways.length && (dips ? dips(tries) && (tries == at || Ways.Under.sunken(y[tries])) : ways[tries].foot) && (tries == at || Math.hypot(x[tries + 1] - x[at], z[tries + 1] - z[at]) <= LONGEST)) tries++;
    }

    private boolean dips(final int i) {
        return i < ways.length && ways[i] instanceof Ways.Under;
    }

    /** Tries one more line. */
    void next() {
        if (done()) return;
        if (dips(from)) {
            dips();
            return;
        }
        if (!ways[from].foot) {
            crossing();
            return;
        }
        if (chosen || tries == from + 1) {
            write();
            return;
        }
        final double t = sweep.go(x[from], z[from], y[from], x[tries], z[tries], true);
        if (sweep.wants < 0) judge(!Double.isNaN(t) && sweep.y == y[tries] && t <= until[tries] - until[from] + SLOWER);
    }

    /** The same under water, where it goes straight through that, up or down as well. */
    private void dips() {
        final Depths water = sweep.depths();
        if (!chosen && tries > from + 1) {
            sweep.looks += tries - from;
            final boolean can = water.line(x[from], y[from] / 16.0, z[from], x[tries], y[tries] / 16.0, z[tries]);
            if (water.wants >= 0) sweep.wants = water.wants;
            else judge(can && water.counts(Math.hypot(x[tries] - x[from], z[tries] - z[from]), (y[tries] - y[from]) / 16.0) <= until[tries] - until[from] + SLOWER);
            return;
        }
        legs.add(water.leg(x[from], y[from] / 16.0, z[from], x[tries], y[tries] / 16.0, z[tries]));
        begin(tries);
    }

    /** The line tried last could not be looked at: as if it led nowhere. */
    void skip() {
        if (chosen || tries == from + 1) crossing();
        else judge(false);
    }

    private void judge(final boolean works) {
        if (works) chosen = true;
        else tries--;
    }

    private void crossing() {
        final double t = until[from + 1] - until[from];
        legs.add(new Leg(ways[from], x[from], y[from] / 16.0, z[from], x[from + 1], y[from + 1] / 16.0, z[from + 1], sweep.going.speed, t, 999, new int[] {y[from], y[from + 1]}));
        begin(from + 1);
    }

    private void write() {
        if (Math.hypot(x[tries] - x[from], z[tries] - z[from]) < 1e-6) {
            begin(tries);
            return;
        }
        final double t = sweep.go(x[from], z[from], y[from], x[tries], z[tries], false);
        if (sweep.wants >= 0) return;
        if (Double.isNaN(t)) {
            changed = true;
            return;
        }
        sweep.legs(x[from], z[from], x[tries], z[tries], legs);
        begin(tries);
    }

    Route route(final Route.Why why, final int looked) {
        return new Route(legs, changed ? Route.Why.CHANGED : why, legs.stream().mapToDouble(Leg::ticks).sum(), looked, sweep.adrift);
    }
}
