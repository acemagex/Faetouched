package dev.acemagex.instinct.core.show;

import java.util.ArrayList;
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

    /** The same boxes, each moved straight up until it is clear of all before it. The first stays where it is. */
    public static List<Box> up(final List<Box> boxes) {
        final List<Box> out = new ArrayList<>(boxes.size());
        for (Box b : boxes) {
            for (Box in = met(b, out); in != null; in = met(b, out)) b = new Box(b.x, in.y - b.high - GAP, b.wide, b.high);
            out.add(b);
        }
        return out;
    }

    private static Box met(final Box b, final List<Box> among) {
        for (final Box o : among) if (b.meets(o)) return o;
        return null;
    }
}
