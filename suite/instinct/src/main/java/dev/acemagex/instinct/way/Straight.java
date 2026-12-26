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

    private final Sweep sweep;
    private final double[] x;
    private final int[] y;
    private final double[] z;
    private final Way[] ways;
    private final Way walk;
    private final Way wade;
    private final List<Leg> legs = new ArrayList<>();
    private double ticks;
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
     * @param took the ticks of each move among them; what is gone on foot is reckoned anew here
     */
    Straight(final Sweep sweep, final double[] x, final int[] y, final double[] z, final Way[] ways, final double[] took) {
        this.sweep = sweep;
        this.x = x;
        this.y = y;
        this.z = z;
        this.ways = ways;
        Way walks = null;
        Way wades = null;
        for (final Way w : sweep.going.body.ways) {
            if (w instanceof Ways.Walk) walks = w;
            if (w instanceof Ways.Wade) wades = w;
        }
        walk = walks;
        wade = wades;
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
        for (int i = 0; i < ways.length; i++) until[i + 1] = until[i] + (ways[i].foot ? far(i) / g.speed(Floors.SKY, slow[i], ways[i] == wade) : took[i]);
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
        while (tries < ways.length && ways[tries].foot) tries++;
    }

    /** Tries one more line. */
    void next() {
        if (done()) return;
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
        ticks += t;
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
        sweep.legs(x[from], z[from], x[tries], z[tries], walk, wade, legs);
        ticks += t;
        begin(tries);
    }

    Route route(final Route.Why why, final int looked) {
        return new Route(legs, changed ? Route.Why.CHANGED : why, ticks, looked);
    }
}
