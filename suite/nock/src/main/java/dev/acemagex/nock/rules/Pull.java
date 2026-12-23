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

    /** The tick the wood begins to creak. */
    public long creaks(final Figures f) {
        return start + ticks(limit - f.creak() - from, f);
    }

    /** The tick the wood cracks: never before it has creaked for as long as it takes to draw through the warning. */
    public long cracks(final Figures f) {
        return Math.max(start + ticks(limit - from, f), creaks(f) + ticks(f.creak(), f));
    }

    /** The tick the string reaches a full draw. */
    public long full(final Figures f) {
        return start + ticks(1 - from, f);
    }

    public Wood wood(final long now, final Figures f) {
        // limbs that bear a full draw never creak: a creak always means that this pull, held on, breaks them
        final boolean breaks = cracks(f) < full(f);
        if (now >= cracks(f) && breaks) return Wood.CRACKED;
        if (now >= full(f)) return Wood.FULL;
        return now >= creaks(f) && breaks ? Wood.CREAKS : Wood.QUIET;
    }

    /** The notch the string falls back into when it is let go. */
    public int notch(final long now, final Figures f) {
        return f.notch(draw(now, f));
    }

    private static long ticks(final double depth, final Figures f) {
        return Math.max(0, (long) Math.ceil(depth / f.speed() - 1e-6));
    }
}
