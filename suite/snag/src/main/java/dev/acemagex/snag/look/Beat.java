package dev.acemagex.snag.look;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The beat of one thread: picture after picture, or tick after tick, each from its start to the start of the next, so that
 * nothing between two of them is missed. The thread itself calls {@link #next}, which only notes the time; the
 * {@link Watcher} reads it from outside. A beat that took too long goes to the judge.
 */
public final class Beat {

    /** What stands still when this beat is late: the picture on the screen, or the world behind it. */
    public enum Kind { PICTURE, WORLD }

    /** What the drawing thread is at: between two pictures (the finished one is handed over, small tasks run), moving things along, which the game does 20 times a second, or drawing. */
    public enum Part { BETWEEN, MOVING, DRAWING }

    /** How much longer than usual each part took, in nanoseconds. */
    public record Extra(long between, long moving, long drawing) {
        public static final Extra NONE = new Extra(0, 0, 0);
    }

    /**
     * A beat that was late. All times in nanoseconds.
     *
     * @param usual   the middle one of the 63 before it
     * @param cpu     how long the thread really ran in it
     * @param exact   whether that figure is good to the microsecond; Java's own comes in steps of 16 ms
     * @param idle    how long the thread usually doesn't run in a beat, stops left out
     * @param stopped how long Java had stopped all threads in it, or -1 when Java doesn't tell
     * @param stops   how many such stops there were
     */
    public record Late(Kind kind, long start, long length, long usual, long cpu, boolean exact, long idle, long stopped, long stops, Extra extra, Around around) {

        public Late(final Kind kind, final long start, final long length, final long usual, final long cpu, final long stopped, final long stops, final Around around) {
            this(kind, start, length, usual, cpu, false, 0, stopped, stops, Extra.NONE, around);
        }

        public long end() {
            return start + length;
        }

        /** Whether the game stood still for the player, and not only stuttered. */
        public boolean still() {
            return kind == Kind.WORLD || length > STILL && length > STILL_TIMES * usual;
        }

        /**
         * The same beat, with the whole computer known to be full: the watcher wasn't woken either for at least half of the time in which
         * nothing was stopped. The figure in {@link Around#busy} is from the second before and can't know that.
         */
        public Late crowded(final List<Span> unwoken) {
            final long held = Span.within(unwoken, start, end());
            if (held == 0 || 2 * held < length - Math.max(0, stopped)) return this;
            return new Late(kind, start, length, usual, cpu, exact, idle, stopped, stops, extra, around.full());
        }
    }

    static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    static final Stops STOPS = Stops.open();
    private static final long MS = 1_000_000L;

    /** A picture is late when it took twice as long as the middle one of those before it, and longer than a fast screen waits for one. */
    private static final long LATE = 8 * MS;
    private static final int LATE_TIMES = 2;
    /** From here on the game stands still. */
    private static final long STILL = 50 * MS;
    private static final int STILL_TIMES = 3;
    private static final long LOOK = 4 * MS;
    /** Until enough pictures were seen. */
    private static final long GUESS = 16 * MS;

    /** The world moves every 50 ms. When 100 ms pass, it stood still for the player. */
    private static final long WORLD_USUAL = 50 * MS;
    private static final long WORLD_LATE = 100 * MS;
    private static final long WORLD_LOOK = 60 * MS;

    private final Kind kind;
    private final Supplier<Around> around;
    private final Consumer<Late> judge;
    /** Null for the world. */
    private final Pace pace;
    private final Senses senses;
    private final Middle usual = new Middle(GUESS);
    private final Middle idle = new Middle(0);
    private final Middle[] usualParts = {new Middle(0), new Middle(0), new Middle(0)};
    private final long[] parts = new long[Part.values().length];

    private volatile Thread thread;
    private volatile long since;
    private volatile long count;
    private volatile long worked;
    private volatile boolean resting;
    private long cpu;
    private long stopped;
    private long stops;
    private int part;
    private long partSince;

    private Beat(final Kind kind, final Senses senses, final Supplier<Around> around, final Consumer<Late> judge, final Pace pace) {
        this.kind = kind;
        this.senses = senses;
        this.around = around;
        this.judge = judge;
        this.pace = pace;
    }

    /** Finds out how to measure; takes some milliseconds. Before the first beat. */
    public static void prepare() {
        if (!Cycles.known()) Cycles.measurePace();
    }

    /** The senses belong to this beat alone. */
    public static Beat picture(final Senses senses, final Supplier<Around> around, final Consumer<Late> judge, final Consumer<Pace.Second> seconds) {
        return new Beat(Kind.PICTURE, senses, around, judge, new Pace(seconds));
    }

    public static Beat world(final Senses senses, final Supplier<Around> around, final Consumer<Late> judge) {
        return new Beat(Kind.WORLD, senses, around, judge, null);
    }

    /** The end of one beat and the start of the next, called by the thread itself. */
    public void next() {
        if (resting) {
            drop();
            return;
        }
        final Thread now = Thread.currentThread();
        final long time = senses.now();
        final long began = since;
        final long ran = senses.ran();
        final long stood = senses.stopped();
        final long times = senses.stops();
        parts[part] += time - partSince;
        if (thread != now) thread = now;
        else if (began != 0) ended(began, time, ran - cpu, stood - stopped, times - stops);
        cpu = ran;
        stopped = stood;
        stops = times;
        parts[0] = parts[1] = parts[2] = 0;
        part = 0;
        partSince = time;
        since = senses.now() | 1; // 0 means resting
    }

    /** Another part of the picture begins. */
    public void turnTo(final Part next) {
        if (since == 0) return;
        final long time = senses.now();
        parts[part] += time - partSince;
        part = next.ordinal();
        partSince = time;
    }

    private void ended(final long began, final long time, final long ran, final long stoodInIt, final long times) {
        final long length = time - began;
        count++;
        worked += length;
        // Java counts a stop only after it has let the threads go. On a full computer that can be in the next beat, which was not stopped for longer than it took.
        final long stood = Math.min(stoodInIt, length);
        final boolean late = length > lateAfter();
        if (late) judge.accept(new Late(kind, began, length, usual(), ran, senses.exact(), idle.get(), senses.tellsStops() ? stood : -1, times, extra(), around.get()));
        if (pace == null) return;
        if (pace.add(began, time, late, ran, stood, times, parts)) pace.close(time, usual(), around.get());
        usual.add(length);
        idle.add(Math.max(0, length - ran - stood));
        for (int i = 0; i < parts.length; i++) usualParts[i].add(parts[i]);
    }

    private Extra extra() {
        if (kind == Kind.WORLD) return Extra.NONE;
        return new Extra(Math.max(0, parts[0] - usualParts[0].get()), Math.max(0, parts[1] - usualParts[1].get()), Math.max(0, parts[2] - usualParts[2].get()));
    }

    /** Forgets the beat that runs now, so that a time nobody asked about is not called late. */
    public void drop() {
        since = 0;
        if (pace != null) pace.drop();
    }

    /** The thread is gone for good, and with it goes everything it held on to: for the world that is all of it. */
    public void leave() {
        drop();
        thread = null;
    }

    /** Resting, it does nothing at all, so that what Snag costs can be measured. */
    public void rest(final boolean rest) {
        resting = rest;
    }

    public Kind kind() {
        return kind;
    }

    private long usual() {
        return kind == Kind.WORLD ? WORLD_USUAL : usual.settled() ? usual.get() : GUESS;
    }

    long lateAfter() {
        return kind == Kind.WORLD ? WORLD_LATE : Math.max(LATE, LATE_TIMES * usual());
    }

    /** From when on the watcher looks: soon enough to see most of what is too much, and not at every picture. */
    long lookAfter() {
        return kind == Kind.WORLD ? WORLD_LOOK : Math.max(LOOK, 5 * usual() / 4);
    }

    Thread thread() {
        return thread;
    }

    /** When the beat that runs now began, or 0. */
    long since() {
        return since;
    }

    long count() {
        return count;
    }

    long worked() {
        return worked;
    }
}
