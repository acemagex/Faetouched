package dev.acemagex.instinct.way;

import java.util.Map;
import java.util.function.DoubleSupplier;
import java.util.function.IntPredicate;

/**
 * The land a creature keeps to: a sphere round its home, cut off by the surface. One that lives on the surface has it down to
 * {@code under} blocks below; one that lives beneath leaves the top {@code free} blocks alone. The other of the two is not a number.
 * Whoever wants to know whether a place is inside asks here.
 *
 * @param land the surface that cuts it off, null where nothing does; @param round the surface over a place is the lowest land within so many blocks of it
 */
public record Area(double x, double y, double z, double radius, double under, double free, Surface land, double round) {
    /** With no surface to cut it off: the whole sphere. */
    public Area(final double x, final double y, final double z, final double radius, final double under, final double free) {
        this(x, y, z, radius, under, free, null, Surface.ROUND);
    }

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

    /** The same, cut off by the land about it. */
    public Area on(final Surface surface) {
        return new Area(x, y, z, radius, under, free, surface, Surface.ROUND);
    }

    /**
     * The part of it that lies so many blocks inside its edge, and as many from its surface; of a small one the inner half. A step to
     * the side may bring the foot of a cliff within reach, and the floor lies deeper at once. So this looks for the lowest land in a
     * circle so much smaller that whoever is that near sees all of it too; for one that lives beneath, in a wider one.
     */
    public Area inside(final double blocks) {
        final boolean beneath = Double.isNaN(under);
        return new Area(x, y, z, Math.max(radius / 2, radius - blocks), Math.max(under / 2, under - blocks), free + blocks, land, beneath ? round + blocks : round - blocks);
    }

    /** Whether a place is inside, as far as its land is read. */
    public boolean holds(final double px, final double py, final double pz) {
        return holds(px, py, pz, new Surface.Hint());
    }

    boolean holds(final double px, final double py, final double pz, final Surface.Hint hint) {
        return near(px, py, pz) && lets(px, py, pz, 0, hint);
    }

    /** Whether the surface lets a place be inside, or one no more than so many blocks above or beneath it. */
    boolean lets(final double px, final double py, final double pz, final double within, final Surface.Hint hint) {
        if (land == null) return true;
        if (!Double.isNaN(under)) return land.reaches(px, pz, round, py + within + under, hint) != 0;
        final double top = py - within + free;
        return top < land.least() || land.reaches(px, pz, round, top, hint) != 1;
    }

    /** Whether the surface says the same of every point no farther than so many blocks over the ground from one, between two heights: lets it be there or not. */
    boolean same(final double px, final double pz, final double least, final double most, final double step, final Surface.Hint hint) {
        final double deep = Double.isNaN(under) ? free : under;
        if (most + deep < land.least()) return true;
        return land.reaches(px, pz, round - step, least + deep, hint) == 1 || land.reaches(px, pz, round + step, most + deep, hint) != 1;
    }

    /** How much of its land is still to be read: another count, and it may hold other places than before. */
    int unread() {
        return land == null ? 0 : land.unread();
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
