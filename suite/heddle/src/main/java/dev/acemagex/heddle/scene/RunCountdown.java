package dev.acemagex.heddle.scene;

/**
 * A timed effect run's count on a client (suite/heddle/docs/scenes-picking-and-effects.md): its ticks left, and its vanilla bursts
 * replayed every {@code repeat} ticks, the first at once. Pure, so the schedule is tested without the game. Internal.
 */
public final class RunCountdown {

    /** What a tick asks of the run. */
    public enum Step { DRAW, WAIT, END }

    private int left;
    private int untilRepeat;

    /** A run with {@code ticks} left; its first draw is at once (the caller draws on starting). */
    public RunCountdown(final int ticks, final int repeat) {
        left = ticks;
        untilRepeat = Math.max(1, repeat);
    }

    /** As {@link #tick(int)}, but while the game is still (paused, or frozen by {@code /tick freeze}) nothing is counted, as the server counts nothing then. */
    public Step tick(final int repeat, final boolean still) {
        return still ? Step.WAIT : tick(repeat);
    }

    /** One client tick: END once the ticks are spent, DRAW every {@code repeat} ticks, else WAIT. */
    public Step tick(final int repeat) {
        if (--left <= 0) return Step.END;
        if (--untilRepeat <= 0) {
            untilRepeat = Math.max(1, repeat);
            return Step.DRAW;
        }
        return Step.WAIT;
    }

    public int left() {
        return left;
    }
}
