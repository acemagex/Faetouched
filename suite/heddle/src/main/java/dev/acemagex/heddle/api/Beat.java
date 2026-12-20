package dev.acemagex.heddle.api;

/**
 * A beat: one every {@code periodTicks}, with a window of {@code windowTicks} either side of each beat, both in game
 * ticks with fractions (a tick is 50 ms). The window is where a press counts as on the beat. Validated: the period is
 * at least 2 ticks, the window is at least 0 and below half the period, so two windows never overlap.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, sections 7 and 8): the beat of a timed input, and of a beat cue.
 */
public record Beat(double periodTicks, double windowTicks) {

    public Beat {
        if (!Double.isFinite(periodTicks) || periodTicks < 2) throw new IllegalArgumentException("a beat's period must be at least 2 ticks, not " + periodTicks);
        if (!Double.isFinite(windowTicks) || windowTicks < 0) throw new IllegalArgumentException("a beat's window must be at least 0 ticks, not " + windowTicks);
        if (windowTicks * 2 >= periodTicks) {
            throw new IllegalArgumentException("a beat's window (" + windowTicks + " either side) must be below half its period (" + periodTicks + ")");
        }
    }

    /** The beat nearest to a moment, given as the beat count (beat number plus the fraction towards the next). */
    public long nearest(final double phase) {
        return Math.round(phase);
    }

    /** How far a moment is from the nearest beat, in ticks (negative: before it). */
    public double offsetTicks(final double phase) {
        return (phase - Math.round(phase)) * periodTicks;
    }

    /** Whether a moment, given as the beat count, falls inside the nearest beat's window (its edges included). */
    public boolean inWindow(final double phase) {
        return Math.abs(offsetTicks(phase)) <= windowTicks;
    }
}
