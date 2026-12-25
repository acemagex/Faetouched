package dev.acemagex.nock.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * An arrow being trued: how far each of its three parts stands off the arrow's line, and how often it was tapped. The arrow turns with the
 * world's clock, and a tap pushes a part straight down as it is turned at that moment: at the top of its swing it comes nearer to the line,
 * lower down it does not. No game class.
 *
 * @param parts how each part stands, in the order of {@link Part}
 * @param taps how often it was tapped
 */
public record Truing(List<Off> parts, int taps) {

    /** Ticks for one turn. */
    public static final int TURN = 32;
    /** How far a tap pushes, in pixels. */
    static final double PUSH = 1;
    /** The most ticks a tap is taken to be late: half a second. */
    static final int MOST_LATE = 10;
    /** Nearer than this to the line a part clicks into place. Above half a push, so that a tap a few ticks off still settles it. */
    static final double SETTLES = 0.6;
    /** The farthest off a part starts, and the farthest it can be pushed. */
    static final int WORST = 3;
    static final double MOST = 4;
    /** Taps the glue gives. */
    public static final int GIVE = 12;

    /** The parts, from the tip to the tail. */
    public enum Part {
        HEAD, WOOD, FEATHERS;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Where a part stands off the line, in pixels, up and to the side, with the arrow not turned. */
    public record Off(double up, double side) {

        public static final Off NONE = new Off(0, 0);

        public Off {
            if (!(Math.hypot(up, side) <= MOST + 1e-6)) throw new IllegalArgumentException("a part stands at most " + MOST + " pixels off, not " + up + ", " + side);
        }

        public double size() {
            return Math.hypot(up, side);
        }

        public boolean isTrue() {
            return size() == 0;
        }

        /** How high it stands over the line with the arrow turned so far. */
        public double height(final double angle) {
            return up * Math.cos(angle) - side * Math.sin(angle);
        }

        private Off pushedDown(final double angle) {
            final double u = up - PUSH * Math.cos(angle);
            final double s = side + PUSH * Math.sin(angle);
            final double size = Math.hypot(u, s);
            if (size <= SETTLES) return NONE;
            final double keep = Math.min(1, MOST / size);
            return new Off(u * keep, s * keep);
        }
    }

    public Truing {
        parts = List.copyOf(parts);
        if (parts.size() != Part.values().length) throw new IllegalArgumentException("an arrow has three parts, not " + parts.size());
        if (taps < 0 || taps > GIVE) throw new IllegalArgumentException("an arrow is tapped 0 to " + GIVE + " times, not " + taps);
    }

    /** A sheaf's arrow as it is glued: each part one to three pixels off, each its own way. */
    public static Truing glued(final Random chance) {
        final List<Off> parts = new ArrayList<>();
        for (int k = 0; k < Part.values().length; k++) {
            final double size = 1 + chance.nextInt(WORST);
            final double way = chance.nextDouble() * 2 * Math.PI;
            parts.add(new Off(size * Math.cos(way), size * Math.sin(way)));
        }
        return new Truing(parts, 0);
    }

    /** How far the arrow is turned at a time of the world's clock. */
    public static double angle(final long ticks, final double partial) {
        return (Math.floorMod(ticks, TURN) + partial) / TURN * 2 * Math.PI;
    }

    /**
     * The world's clock as somebody saw it who taps: as much behind the server's as their messages take to come and go, and no more than
     * {@link #MOST_LATE} ticks, whatever a client says. A world that stands still is seen as it is.
     *
     * @param latency in thousandths of a second
     * @param rate how many ticks the world makes in a second
     */
    public static long seen(final long now, final int latency, final float rate, final boolean runs) {
        return runs ? now - Math.clamp((long) (latency * rate / 1000), 0, MOST_LATE) : now;
    }

    public Off off(final Part part) {
        return parts.get(part.ordinal());
    }

    /** The part pushed down with the arrow turned so far. A part that is true is left alone, and so is an arrow whose glue is set. */
    public Truing tapped(final Part part, final double angle) {
        if (off(part).isTrue() || over()) return this;
        final List<Off> next = new ArrayList<>(parts);
        next.set(part.ordinal(), off(part).pushedDown(angle));
        return new Truing(next, taps + 1);
    }

    public boolean isTrue() {
        return parts.stream().allMatch(Off::isTrue);
    }

    /** Nothing more to do: it is true, or its glue is set. */
    public boolean over() {
        return taps >= GIVE || isTrue();
    }

    public int left() {
        return GIVE - taps;
    }

    /** From 1, all three parts true, to 0, all three as far off as they can start. */
    public double score() {
        return Math.max(0, 1 - parts.stream().mapToDouble(Off::size).sum() / (WORST * parts.size()));
    }

    /**
     * Where a part is drawn. One that is off is never drawn nearer than a pixel, for less would be hard to see: whatever swings is off, and
     * whatever is true stands still.
     */
    public Off drawn(final Part part) {
        final Off off = off(part);
        if (off.isTrue() || off.size() >= 1) return off;
        return new Off(off.up() / off.size(), off.side() / off.size());
    }
}
