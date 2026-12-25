package dev.acemagex.snag.look;

import java.util.function.Consumer;

/**
 * Counts the pictures second by second, and how often a screen would have had no new one to show.
 *
 * <p>A screen takes the newest finished picture at its own even pace. When none was finished since the last time, it shows the old
 * one once more: that is what the eye sees as a stutter. Nobody inside the game knows at which moments the screen does so, only how
 * often. So Snag lays an even row of such moments over the time, and over many pictures the count comes out right.
 */
public final class Pace {

    /** The screens it counts for, in pictures a second. */
    public static final int[] SCREENS = {60, 120, 144};
    private static final long SECOND = 1_000_000_000L;

    /**
     * One second of play, or a little more. Times are nanoseconds.
     *
     * @param middle  what a picture usually took at the end of it
     * @param late    pictures that were late against those around them
     * @param missed  for each of {@link #SCREENS}, how often it would have had no new picture
     * @param parts   the time in each {@link Beat.Part}, by its number
     */
    public record Second(long start, long length, int pictures, long middle, long longest, int late, int[] missed, long ran, long stopped, long stops, long[] parts, Around around) {
    }

    private final Consumer<Second> done;
    private long began;
    private int pictures;
    private long longest;
    private int late;
    private long ran;
    private long stopped;
    private long stops;
    private int[] missed;
    private long[] parts;

    Pace(final Consumer<Second> done) {
        this.done = done;
        afresh(0);
    }

    private void afresh(final long now) {
        began = now;
        pictures = 0;
        longest = 0;
        late = 0;
        ran = 0;
        stopped = 0;
        stops = 0;
        missed = new int[SCREENS.length];
        parts = new long[Beat.Part.values().length];
    }

    /** How often a screen of this speed asked for a picture between the two times and got the old one. */
    static int missed(final long from, final long to, final int screen) {
        final long every = SECOND / screen;
        return (int) Math.max(0, Math.floorDiv(to, every) - Math.floorDiv(from, every) - 1);
    }

    /** How many refreshes a picture of this length leaves without a new one, on average over all moments at which it can begin. */
    public static double lost(final long length, final int screen) {
        return Math.max(0, length * (double) screen / SECOND - 1);
    }

    /** One picture. Answers true when a second is over; then {@link #close} has to follow. */
    boolean add(final long start, final long end, final boolean wasLate, final long ranInIt, final long stoppedInIt, final long stopsInIt, final long[] itsParts) {
        if (began == 0) afresh(start);
        pictures++;
        longest = Math.max(longest, end - start);
        if (wasLate) late++;
        ran += ranInIt;
        stopped += stoppedInIt;
        stops += stopsInIt;
        for (int i = 0; i < SCREENS.length; i++) missed[i] += missed(start, end, SCREENS[i]);
        for (int i = 0; i < parts.length; i++) parts[i] += itsParts[i];
        return end - began >= SECOND;
    }

    void close(final long end, final long middle, final Around around) {
        done.accept(new Second(began, end - began, pictures, middle, longest, late, missed, ran, stopped, stops, parts, around));
        afresh(end);
    }

    /** The time until the next picture is nobody's. */
    void drop() {
        began = 0;
    }
}
