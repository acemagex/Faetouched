package dev.acemagex.nock.rules;

/**
 * One pull at the string, from the press to the letting go. How deep it is, when the wood creaks and when it cracks all follow
 * from the time alone, so the two sides work out the same and nothing is sent while somebody draws. No game class.
 *
 * @param from the depth the string was held at when the pull began
 * @param limit how deep the limbs can go
 * @param start the tick it began
 */
public record Pull(double from, double limit, long start) {

    /** What the wood says at a moment of a pull. */
    public enum Wood {
        /** It bends. */
        QUIET,
        /** It is close to its limit: let go. */
        CREAKS,
        /** It broke. */
        CRACKED,
        /** It holds at a full draw. */
        FULL
    }

    public static Pull begin(final Bow bow, final Figures f, final long now) {
        return new Pull(bow.draw(f), bow.limbs().limit(f), now);
    }

    /** How deep the string is, 1 a full draw. */
    public double draw(final double now, final Figures f) {
        return Math.min(1, from + f.speed() * Math.max(0, now - start));
    }

    /**
     * Whether this pull, held on, breaks the bow: the limbs bear no full draw. Only then does the wood creak, so a creak always
     * means it; and only then is the bow not tillered ({@link Bow#tillered}).
     */
    public boolean breaks() {
        return limit < 1;
    }

    /** The tick the wood begins to creak, if it breaks. */
    public long creaks(final Figures f) {
        return start + ticks(limit - f.creak() - from, f);
    }

    /** The tick the wood cracks, if it breaks: never before it has creaked for as long as it takes to draw through the warning. */
    public long cracks(final Figures f) {
        return Math.max(start + ticks(limit - from, f), creaks(f) + ticks(f.creak(), f));
    }

    /** The tick the string reaches a full draw. */
    public long full(final Figures f) {
        return start + ticks(1 - from, f);
    }

    public Wood wood(final long now, final Figures f) {
        if (breaks() && now >= cracks(f)) return Wood.CRACKED;
        if (now >= full(f)) return Wood.FULL;
        return breaks() && now >= creaks(f) ? Wood.CREAKS : Wood.QUIET;
    }

    /** The notch the string falls back into when it is let go. */
    public int notch(final long now, final Figures f) {
        return f.notch(draw(now, f));
    }

    private static long ticks(final double depth, final Figures f) {
        return Math.max(0, (long) Math.ceil(depth / f.speed() - 1e-6));
    }
}
