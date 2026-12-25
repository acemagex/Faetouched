package dev.acemagex.anneal.rules;

/**
 * A hearth's fire: it stands at one heat by itself, and each pull of the bellows drives it higher for a while. Pure; no game.
 *
 * @param steady the heat it stands at
 * @param soak   how slowly a piece follows the fire, in ticks
 * @param pull   the degrees one pull adds
 * @param most   the most the pulls can add together
 * @param fade   how slowly what the pulls added sinks again, in ticks
 * @param stroke the ticks one pull takes: another before it is over does nothing
 */
public record Fire(double steady, double soak, double pull, double most, double fade, int stroke) {

    /** How far below its burning a metal stops when nobody works the bellows. */
    public static final double SHORT_OF_BURNING = 20;

    /** What the pulls have added, as it stood at the last of them. */
    public record Blaze(double extra, long at) {
        public static final Blaze NONE = new Blaze(0, -72_000);

        /** The same on a clock that reads {@code now}: pulls still to come were made in another world, and drive no fire here. */
        public Blaze on(final long now) {
            return at > now ? NONE : this;
        }
    }

    /** What the pulls still add at a time. */
    public double extra(final Blaze blaze, final long now) {
        return blaze.extra() * StrictMath.exp(-Math.max(0, now - blaze.at()) / fade);
    }

    /** Whether the bellows are ready for another pull. */
    public boolean ready(final Blaze blaze, final long now) {
        return now - blaze.at() >= stroke || now < blaze.at();
    }

    public Blaze pulled(final Blaze blaze, final long now) {
        return new Blaze(Math.min(most, extra(blaze, now) + pull), now);
    }

    /**
     * How a piece of this metal, read at {@code piece.at()}, heats in this fire. The fire by itself never takes a metal to
     * its burning, however hot a file makes it: a piece forgotten in a hearth is safe, and only the bellows burn one.
     */
    public Course heating(final Metal metal, final Piece piece, final Blaze blaze) {
        final double stands = Math.min(steady, metal.burnsFrom() - SHORT_OF_BURNING);
        return new Course.Heating(piece.degrees(), stands, soak, extra(blaze, piece.at()), fade);
    }
}
