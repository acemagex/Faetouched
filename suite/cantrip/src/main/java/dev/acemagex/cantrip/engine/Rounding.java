package dev.acemagex.cantrip.engine;

/**
 * How a hit's amount is rounded [contract 2.4 steps 4 and 5]: the one rule, in one place, chosen by the server setting
 * {@code rounding}.
 *
 * <p>The default is {@link #UP}, the reference game's rule (the author, 2026-12-12, after weighing rounding down: "I'd
 * like to mimic that choice, because I'm sure there's a good reason"): a hit of 3 at 50% lands 2, and a hit of 1 gets
 * through any resistance below 100. {@link #TOWARD_ZERO} is an optional mode: 3 at 50% lands 1, and a hit of 1 against
 * any resistance above 0 lands nothing.
 *
 * <p><b>A heal by resistance past 100% always rounds toward zero,</b> in both modes: 3 at 150% heals 1, 7 at 150% heals 3.
 * (A heal piece's written amount is made whole by {@link #whole}, which follows the mode: up by default.) This part is the
 * pack's own (the reference game has no healing by resistance): it is the one signed formula carried through, a hit
 * rounded up being a heal rounded toward zero. It is truncation, never a floor, which would round −1.5 to −2.
 */
public enum Rounding {
    /** A hit rounds up (away from zero); a heal by resistance rounds toward zero. The default. */
    UP,
    /** Truncation: a hit and a heal both round toward zero. */
    TOWARD_ZERO;

    /** {@code numerator / denominator} rounded by this rule; {@code denominator} is positive. */
    public long divide(final long numerator, final long denominator) {
        if (this == UP && numerator > 0) return Math.ceilDiv(numerator, denominator);
        return numerator / denominator;                                                     // Java's division truncates
    }

    /** A weapon hit's amount through a resistance other than 0 [contract 2.12, point 7]: {@code amount × (100 − r) / 100},
     *  made whole by this rule; nothing at 100 or past it. The game's amounts are floats, so a hair over a whole number is
     *  that number, not the next. */
    public long weapon(final double amount, final int resistance) {
        return whole(amount * Math.max(0, 100 - resistance) / 100 + (this == UP ? -HAIR : HAIR));
    }

    /** What floats add to a whole number by their own rounding. */
    static final double HAIR = 1e-4;

    /** A written amount made whole by this rule (a heal piece's {@code amount}): up, or toward zero. Never below 0. */
    public long whole(final double amount) {
        if (!(amount > 0)) return 0;
        return this == UP ? (long) Math.ceil(amount) : (long) amount;
    }
}
