package dev.acemagex.helve.client;

import java.util.Arrays;

/** How a page is laid out on the screen's left half, in GUI pixels. Numbers only. */
final class PageBox {

    /** Between two columns. */
    static final int GAP = 8;
    /** Kept free at the screen's edges and beside the crosshair, the backing's own rim included. */
    static final int EDGE = 6;
    static final int BESIDE = 14;
    private static final int WIDEST = 300;

    private PageBox() {
    }

    /** How wide a page may be. */
    static int room(final int screenWide) {
        return Math.max(80, Math.min(WIDEST, screenWide / 2 - BESIDE - EDGE));
    }

    /**
     * How far left of the crosshair a page ends that stands beside a part: just past the part if the screen has the room for both, and
     * never on the crosshair.
     *
     * @param part how far left of the crosshair the part begins
     */
    static double beside(final double part, final double wide, final int screenWide) {
        return Math.max(BESIDE, Math.min(part + EDGE, screenWide / 2.0 - EDGE - wide));
    }

    /** How many lines fit under one another. */
    static int lines(final int screenHigh) {
        return Math.max(1, (screenHigh - 2 * EDGE) / WordBox.ROW);
    }

    /**
     * Each column as wide as its widest cell if all fit. Otherwise the narrow ones keep their width and the others share the rest evenly,
     * so a column of numbers is never broken for a long name's sake.
     */
    static int[] columns(final int[] widest, final int room) {
        final int[] out = new int[widest.length];
        Arrays.fill(out, -1);
        int left = room - GAP * (widest.length - 1);
        int open = widest.length;
        while (open > 0) {
            final int share = left / open;
            final int before = open;
            for (int i = 0; i < out.length; i++) if (out[i] < 0 && widest[i] <= share) {
                out[i] = widest[i];
                left -= widest[i];
                open--;
            }
            if (open == before) {
                for (int i = 0; i < out.length; i++) if (out[i] < 0) out[i] = share;
                open = 0;
            }
        }
        return out;
    }

    /** The first line shown after a turn of the wheel: never so far that room is left at the end. */
    static int scrolled(final int top, final int by, final int lines, final int shown) {
        return Math.max(0, Math.min(top + by, lines - shown));
    }
}
