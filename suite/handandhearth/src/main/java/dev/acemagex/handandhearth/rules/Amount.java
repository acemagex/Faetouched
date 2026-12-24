package dev.acemagex.handandhearth.rules;

/**
 * The one kind of number the core knows: a whole count of thousandths. Every dose, pool, level and reading is one, so
 * nothing is rounded on the way and one long step equals many short ones exactly. Pure; no game.
 */
public final class Amount {

    /** One, as a data file writes it. */
    public static final long ONE = 1000;
    /** The largest number there is, either side of 0: far below where a sum of two could run over. */
    public static final long MOST = 1_000_000_000L * ONE;
    /** Longer than anything takes. */
    public static final long NEVER = Long.MAX_VALUE;

    private Amount() {
    }

    /** Whether a file's number is a whole count of thousandths, and not too large. */
    public static boolean fits(final double number) {
        // 0.007 * 1000 is a little over 7, so what is asked is whether the count, divided again, is the very same number
        return Math.abs(number) <= (double) MOST / ONE && (double) of(number) / ONE == number;
    }

    /** A number, to the nearest thousandth and no larger than there is; 0 for one that is no number. */
    public static long of(final double number) {
        return held(Math.round(number * ONE), -MOST, MOST);
    }

    public static double number(final long amount) {
        return (double) amount / ONE;
    }

    static long held(final long value, final long lo, final long hi) {
        return Math.max(lo, Math.min(hi, value));
    }

    /** How many steps of {@code by} it takes to cover {@code way} (0 or more), the last one going over if it must. */
    static long steps(final long way, final long by) {
        return way <= 0 ? 0 : (way - 1) / by + 1;
    }

    /** A value after {@code ticks} of the same change, held between two bounds it starts within. */
    static long moved(final long value, final long rate, final long ticks, final long lo, final long hi) {
        if (rate == 0) return value;
        final long bound = rate > 0 ? hi : lo;
        return ticks >= steps(Math.abs(bound - value), Math.abs(rate)) ? bound : value + rate * ticks;
    }
}
