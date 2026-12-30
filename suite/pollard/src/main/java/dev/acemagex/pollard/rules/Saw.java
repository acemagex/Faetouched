package dev.acemagex.pollard.rules;

/**
 * One hold of the saw in the back cut, from the press to the letting go. How thin the hinge is, when the trunk creaks and when
 * the hinge is gone all follow from the time alone, so the two sides work out the same and nothing is sent while somebody
 * saws. Every figure is a placeholder until the author has played it.
 *
 * @param done  the ticks of sawing done before this hold
 * @param whole the ticks it takes to saw the hinge right through
 * @param start the tick this hold began
 */
public record Saw(int done, int whole, long start) {

    /** What the trunk says at a moment of a hold. */
    public enum Wood {
        /** The hinge is still too thick for the tree to go over: let go here and it stands. */
        HOLDS,
        /** The hinge is thin enough: let go. */
        CREAKS,
        /** Sawn through: nothing steers the fall. */
        GONE
    }

    /** The ticks the creaking lasts. As long for every trunk: a thick one takes longer to saw, not less heed. */
    public static final int CREAKS = 24;
    /** The ticks a pixel of wood takes. */
    private static final double A_PIXEL = 5;
    /** The share of the trunk the notch has already taken. */
    private static final double NOTCH = 0.3;

    public Saw {
        if (whole <= CREAKS) throw new IllegalArgumentException("a hinge takes more than " + CREAKS + " ticks to saw through, not " + whole);
        if (done < 0 || done > whole) throw new IllegalArgumentException("a hold begins with 0 to " + whole + " ticks done, not " + done);
    }

    /** The ticks it takes to saw through a trunk of this radius in pixels, its notch cut. */
    public static int whole(final int radius) {
        return Math.max(2 * CREAKS, (int) Math.round(2 * radius * (1 - NOTCH) * A_PIXEL));
    }

    /** The ticks of sawing done by now: what is kept when the saw is let go. */
    public int done(final long now) {
        return (int) Math.min(whole, done + Math.max(0, now - start));
    }

    /** How much of the hinge is left, from 1 (not begun) to 0, between ticks too. */
    public double hinge(final double now) {
        return 1 - Math.min(whole, done + Math.max(0, now - start)) / whole;
    }

    /** The tick the trunk begins to creak. */
    public long creaks() {
        return start + Math.max(0, whole - CREAKS - done);
    }

    /** The tick the hinge is gone. */
    public long gone() {
        return start + whole - done;
    }

    public Wood wood(final long now) {
        if (now >= gone()) return Wood.GONE;
        return now >= creaks() ? Wood.CREAKS : Wood.HOLDS;
    }
}
