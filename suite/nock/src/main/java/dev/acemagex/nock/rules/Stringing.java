package dev.acemagex.nock.rules;

/**
 * One try at stringing a tillered bow, from the press to the letting go. The bow is bent against the stick until the notch in its tip
 * meets the string's loop, which hangs still. How far it is bent follows from the time alone, so the two sides work out the same and
 * nothing is sent while somebody bends it. No game class.
 *
 * @param start the tick it began
 */
public record Stringing(long start) {

    /** How a try ends. */
    public enum End {
        /** The tip had not come to the loop: it slips off, and nothing is lost. */
        SLIPPED,
        /** The loop is in the notch. */
        STRUNG,
        /** It is in the notch, but the bow was bent well past it: it shoots a little less true. */
        STRAINED
    }

    /** The way to the loop, 1 where the tip meets it. It is walked evenly, so the eye can tell when the tip will be there. */
    public double way(final double now, final Figures f) {
        return Math.min(Math.max(0, now - start), stops(f)) / f.meetTicks();
    }

    /** How deep the limbs are bent, as a draw. */
    public double draw(final double now, final Figures f) {
        return Math.min(1, BowShape.evenly(way(now, f), f.brace()));
    }

    /** How it ends when it was held for so many ticks. */
    public static End end(final long held, final Figures f) {
        if (held < f.meetTicks() - f.meetSpare()) return End.SLIPPED;
        return held <= f.meetTicks() + f.meetSpare() ? End.STRUNG : End.STRAINED;
    }

    /** How long somebody held it as they saw it, who hears of the world this many milliseconds late and is heard as late. Only so much is allowed them. */
    public static long seen(final long held, final int latency, final Figures f) {
        return held - Math.clamp(latency / 50, 0, f.meetSpare());
    }

    /** The trueness it costs to have held it so long. */
    public static double strain(final long held, final Figures f) {
        return Math.clamp((held - f.meetTicks() - f.meetSpare()) * f.strain(), 0, f.mostStrain());
    }

    /** The ticks after which the bow bends no further: then the strain is at its most, and whoever forgets to let go loses no more. */
    static long stops(final Figures f) {
        return f.meetTicks() + f.meetSpare() + (long) Math.ceil(f.mostStrain() / f.strain() - 1e-6);
    }
}
