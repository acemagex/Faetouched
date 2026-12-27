package dev.acemagex.instinct.core.show;

import java.util.List;

/** Keeps the labels on a screen from lying over one another. */
public final class Stack {
    /** Left upon a gap that tells two apart. */
    private static final double GAP = 1;

    /** Where a label would lie: its left and top edge, y going down. */
    public record Box(double x, double y, double wide, double high) {
        private boolean meets(final Box o) {
            return x < o.x + o.wide && o.x < x + wide && y < o.y + o.high && o.y < y + high;
        }
    }

    private Stack() {
    }

    /**
     * The same box, moved straight up until it is clear of all of those; null where that would take it farther than so much, since
     * nobody could tell then what it belongs to.
     */
    public static Box up(final Box box, final List<Box> among, final double most) {
        Box b = box;
        for (Box in = met(b, among); in != null; in = met(b, among)) {
            b = new Box(b.x, in.y - b.high - GAP, b.wide, b.high);
            if (box.y - b.y > most) return null;
        }
        return b;
    }

    /** The same box, moved to the left so that it neither leaves a screen so wide nor lies under what stands in its upper right corner, so wide and high. */
    public static Box beside(final Box b, final double screen, final double wide, final double high) {
        final double right = b.y < high ? screen - wide : screen;
        return b.x + b.wide <= right ? b : new Box(right - b.wide, b.y, b.wide, b.high);
    }

    private static Box met(final Box b, final List<Box> among) {
        for (final Box o : among) if (b.meets(o)) return o;
        return null;
    }
}
