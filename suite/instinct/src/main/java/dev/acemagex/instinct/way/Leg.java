package dev.acemagex.instinct.way;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One straight piece of a route: which way it goes, from where to where, the fastest it may go there in blocks a tick, the ticks it
 * takes, and the least room over the ground along it, in blocks (999 for open sky). {@code under} is the ground along it at even
 * distances from its beginning to its end, in sixteenths: one floor may lie over another, so where it is says nothing without it.
 */
public record Leg(Way way, double x0, double y0, double z0, double x1, double y1, double z1, double pace, double ticks, double room, int[] under) {
    /** Blocks over the ground from its beginning to its end. */
    public double far() {
        return Math.hypot(x1 - x0, z1 - z0);
    }

    /** Blocks that it goes: under water up and down as well. */
    double length() {
        return way instanceof Ways.Under ? Math.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0) + (z1 - z0) * (z1 - z0)) : far();
    }

    /** How far along it a point is, in blocks: 0 before it begins, all of it past its end. */
    public double along(final double x, final double z) {
        final double far = far();
        return far < 1e-6 ? 0 : Math.max(0, Math.min(far, ((x - x0) * (x1 - x0) + (z - z0) * (z1 - z0)) / far));
    }

    double x(final double along) {
        return x0 + (x1 - x0) * share(along);
    }

    double z(final double along) {
        return z0 + (z1 - z0) * share(along);
    }

    private double share(final double along) {
        final double far = far();
        return far < 1e-6 ? 1 : Math.max(0, Math.min(1, along / far));
    }

    /** The ground at so many blocks along it, in sixteenths. */
    int ground(final double along) {
        return under[(int) Math.round(share(along) * (under.length - 1))];
    }

    /**
     * Points along it, its two ends with them, so that a line through them is nowhere farther than so many blocks above or beneath the
     * ground it goes over: x, y and z each. To draw it, for a straight line from end to end would cut through every hill.
     */
    public List<double[]> points(final double within) {
        final List<double[]> out = new ArrayList<>();
        final int last = under.length - 1;
        out.add(new double[] {x0, y0, z0});
        int from = 0;
        double least = -Double.MAX_VALUE; // how steep a line from there may be at the least, and at the most, to come by all since
        double most = Double.MAX_VALUE;
        for (int i = 1; i < last; i++) {
            final double rise = (under[i] - under[from]) / 16.0;
            if (rise / (i - from) < least || rise / (i - from) > most) { // the last one still did
                from = i - 1;
                out.add(new double[] {x0 + (x1 - x0) * from / last, under[from] / 16.0, z0 + (z1 - z0) * from / last});
                least = -Double.MAX_VALUE;
                most = Double.MAX_VALUE;
            }
            final double by = (under[i] - under[from]) / 16.0;
            least = Math.max(least, (by - within) / (i - from));
            most = Math.min(most, (by + within) / (i - from));
        }
        if (last > 1) { // the end is a point whatever lies before it
            final double by = (y1 - under[from] / 16.0) / (last - from);
            if ((by < least || by > most) && last - 1 > from) out.add(new double[] {x0 + (x1 - x0) * (last - 1) / last, under[last - 1] / 16.0, z0 + (z1 - z0) * (last - 1) / last});
        }
        out.add(new double[] {x1, y1, z1});
        return out;
    }

    /** Two legs are the same if they say the same, their ground too: a record would only ask whether it is one and the same array. */
    @Override
    public boolean equals(final Object o) {
        return o instanceof Leg l && way == l.way && x0 == l.x0 && y0 == l.y0 && z0 == l.z0 && x1 == l.x1 && y1 == l.y1 && z1 == l.z1 && pace == l.pace && ticks == l.ticks && room == l.room && Arrays.equals(under, l.under);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(new double[] {x0, y0, z0, x1, y1, z1, pace});
    }

    @Override
    public String toString() {
        return way + " from " + x0 + " " + y0 + " " + z0 + " to " + x1 + " " + y1 + " " + z1 + " at " + pace + ", room " + room;
    }

    /** The same, gone at another pace. */
    Leg at(final double other) {
        return other == pace ? this : new Leg(way, x0, y0, z0, x1, y1, z1, other, ticks * pace / other, room, under);
    }

    /** The same off an edge or up one: only the ground that it goes over takes another time, not its fall or its jump. */
    Leg over(final double other) {
        return other == pace ? this : new Leg(way, x0, y0, z0, x1, y1, z1, other, ticks + far() / other - far() / pace, room, under);
    }

    /** What is left of it from a point on, which is one where its ground was {@link #looked} at; null at its end. */
    Leg from(final double along) {
        final int last = under.length - 1;
        final int at = far() < 1e-6 ? last : (int) Math.round(along / far() * last);
        if (at >= last) return null;
        return at == 0 ? this : new Leg(way, x(along), ground(along) / 16.0, z(along), x1, y1, z1, pace, ticks * (1 - along / far()), room, Arrays.copyOfRange(under, at, last + 1));
    }

    /** It up to such a point; null at its beginning. */
    Leg until(final double along) {
        if (way instanceof Ways.Under && along >= far()) return this; // straight up or down it is no length over the ground
        final int last = under.length - 1;
        final int at = far() < 1e-6 ? 0 : (int) Math.round(along / far() * last);
        if (at <= 0) return null;
        return at >= last ? this : new Leg(way, x0, y0, z0, x(along), ground(along) / 16.0, z(along), pace, ticks * along / far(), room, Arrays.copyOfRange(under, 0, at + 1));
    }

    /** The nearest point along it where its ground was looked at, in blocks. */
    double looked(final double along) {
        return Math.round(share(along) * (under.length - 1)) * far() / Math.max(1, under.length - 1);
    }
}
