package dev.acemagex.handandhearth.rules;

/** From where to where a number is meant, both ends included. */
public record Span(long min, long max) {

    /** No bound at all. */
    public static final Span ALL = new Span(Long.MIN_VALUE, Long.MAX_VALUE);
    /** More than 0. */
    public static final Span ANY = new Span(1, Long.MAX_VALUE);
    /** Exactly 0. */
    public static final Span NONE = new Span(0, 0);

    public boolean has(final long value) {
        return value >= min && value <= max;
    }

    /** Halfway through it, for a number that is never under 0. */
    long middle() {
        final long from = Math.max(0, min);
        return from + (max - from) / 2;
    }

    public Fit fit(final long value) {
        return value < min ? Fit.TOO_LITTLE : value > max ? Fit.TOO_MUCH : Fit.RIGHT;
    }

    /**
     * The first tick at which the answer to {@link #has} may turn, for a value that changes by {@code rate} a tick and stops
     * at {@code lo} or {@code hi}; {@link Amount#NEVER} if it stays as it is. A value may jump right over a narrow span: then
     * this is the tick of the jump.
     */
    long turn(final long value, final long rate, final long lo, final long hi) {
        if (rate == 0) return Amount.NEVER;
        if (rate > 0) {
            if (value < min) return hi >= min ? Amount.steps(min - value, rate) : Amount.NEVER;
            return value <= max && hi > max ? (max - value) / rate + 1 : Amount.NEVER;
        }
        if (value > max) return lo <= max ? Amount.steps(value - max, -rate) : Amount.NEVER;
        return value >= min && lo < min ? (value - min) / -rate + 1 : Amount.NEVER;
    }
}
