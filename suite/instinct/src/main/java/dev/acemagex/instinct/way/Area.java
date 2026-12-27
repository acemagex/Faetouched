package dev.acemagex.instinct.way;

import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.IntPredicate;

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

    /** Blocks from a place to its edge; less than 0 outside. */
    double left(final double px, final double py, final double pz) {
        return radius - off(px, py, pz);
    }

    /**
     * Whether one that has been inside leaves it by going on from over one spot to a point: as {@link #over}, where that is farther from
     * home over the ground. A step up toward home may lift it over the edge for a moment, and going on it comes in by itself; more than
     * so many blocks beyond it is no step.
     */
    boolean strays(final double fromX, final double fromZ, final double px, final double py, final double pz, final double most) {
        final double left = left(px, py, pz);
        return left < 0 && (left < -most || Math.hypot(px - x, pz - z) > Math.hypot(fromX - x, fromZ - z));
    }

    private double off(final double px, final double py, final double pz) {
        return Math.sqrt((px - x) * (px - x) + (py - y) * (py - y) + (pz - z) * (pz - z));
    }

    /** The part of it that lies so many blocks inside its edge; of a small one the inner half of its radius. */
    public Area inside(final double blocks) {
        return new Area(x, y, z, Math.max(radius / 2, radius - blocks), under, free);
    }

    /** @param surface the height of the land over that place, asked only for one that is near enough; not a number where there is none, and nothing is cut off */
    public boolean holds(final double px, final double py, final double pz, final DoubleSupplier surface) {
        if (!near(px, py, pz)) return false;
        final double top = surface.getAsDouble();
        return Double.isNaN(top) || (Double.isNaN(under) ? py < top - free : py >= top - under);
    }

    /**
     * The last point by which a way leads out of an area: one outside that follows on one inside, or its end. -1 for a way that
     * does not, as one that comes in from outside.
     *
     * @param holds whether a point of the way is inside
     */
    public static int leaves(final int points, final IntPredicate holds) {
        boolean next = false;
        for (int i = points - 1; i >= 0; i--) {
            final boolean in = holds.test(i);
            if (!in && i == points - 1) return i;
            if (in && next) return i + 1;
            next = !in;
        }
        return -1;
    }

    /** Whether a step leads out over its edge to one side. One straight down does not, however deep: nothing could hold who falls, and it is put back once it stands. */
    public boolean over(final double fromX, final double fromY, final double fromZ, final double toX, final double toY, final double toZ) {
        return near(fromX, fromY, fromZ) && !near(toX, toY, toZ) && Math.hypot(toX - x, toZ - z) > Math.hypot(fromX - x, fromZ - z);
    }
}
