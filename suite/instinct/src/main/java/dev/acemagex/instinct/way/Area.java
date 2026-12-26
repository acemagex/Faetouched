package dev.acemagex.instinct.way;

import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.IntFunction;

/**
 * The land a creature keeps to: a sphere round its home, cut off by the surface. One that lives on the surface has it down to
 * {@code under} blocks below; one that lives beneath leaves the top {@code free} blocks alone. The other of the two is not a number.
 * Whoever wants to know whether a place is inside asks here.
 */
public record Area(double x, double y, double z, double radius, double under, double free) {
    /** By the numbers of a creature's file, round its home. */
    public static Area of(final Map<String, Double> numbers, final double x, final double y, final double z) {
        return new Area(x, y, z, numbers.get("radius"), numbers.getOrDefault("under", Double.NaN), numbers.getOrDefault("free", Double.NaN));
    }

    /** Whether a place is no further from home than its radius, to any side, up or down. */
    public boolean near(final double px, final double py, final double pz) {
        return off(px, py, pz) <= radius;
    }

    private double off(final double px, final double py, final double pz) {
        return Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
    }

    /**
     * What a way keeps to that begins there: so many blocks inside its edge; or as far out as it begins, for one who stands nearer to
     * the edge than that. Whoever stands outside comes in by any way, and then stays in.
     */
    public Area keeps(final double px, final double py, final double pz, final double inside) {
        final double off = off(px, py, pz);
        final double least = Math.max(radius / 2, radius - inside);
        return wide(off <= radius ? Math.max(least, off) : least);
    }

    /** The same round its home, with another radius. */
    Area wide(final double blocks) {
        return new Area(x, y, z, blocks, under, free);
    }

    /** @param surface the height of the land over that place; asked only for one that is near enough */
    public boolean holds(final double px, final double py, final double pz, final DoubleSupplier surface) {
        if (!near(px, py, pz)) return false;
        final double top = surface.getAsDouble();
        return Double.isNaN(under) ? py < top - free : py >= top - under;
    }

    /**
     * The last point by which a way leads out over its edge: one outside that follows on one inside, or its end. -1 for a way that
     * does not, as one that comes in from outside.
     *
     * @param at the x, y and z of a point of the way
     */
    public int leaves(final int points, final IntFunction<double[]> at) {
        boolean next = false;
        for (int i = points - 1; i >= 0; i--) {
            final double[] p = at.apply(i);
            final boolean in = near(p[0], p[1], p[2]);
            if (!in && i == points - 1) return i;
            if (in && next) return i + 1;
            next = !in;
        }
        return -1;
    }

    /** Whether a step leads out over its edge to one side. One straight down does not, however deep: nothing could hold who falls. */
    public boolean over(final double fromX, final double fromY, final double fromZ, final double toX, final double toY, final double toZ) {
        return near(fromX, fromY, fromZ) && !near(toX, toY, toZ) && Math.hypot(toX - x, toZ - z) > Math.hypot(fromX - x, fromZ - z);
    }
}
