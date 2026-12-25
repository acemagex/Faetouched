package dev.acemagex.snag.look;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The beat of one thread: frame after frame, or tick after tick, each from its start to the start of the next, so that
 * nothing between two of them is missed. The thread itself calls {@link #next}, which only notes the time; the
 * {@link Watcher} reads it from outside. A beat that took too long goes to the judge.
 */
public final class Beat {

    /** What stands still when this beat is late: the picture on the screen, or the world behind it. */
    public enum Kind { PICTURE, WORLD }

    /**
     * A beat that was late. All times in nanoseconds.
     *
     * @param cpu     how long the thread really ran in it
     * @param stopped how long Java had stopped all threads in it, or -1 when Java doesn't tell
     * @param stops   how many such stops there were
     */
    public record Late(Kind kind, long start, long length, long usual, long cpu, long stopped, long stops, Around around) {

        public long end() {
            return start + length;
        }

        /**
         * The same beat, with the whole computer known to be full: the watcher wasn't woken either for at least half of the time in which
         * nothing was stopped. The figure in {@link Around#busy} is from the second before and can't know that.
         */
        public Late crowded(final List<Span> unwoken) {
            final long held = Span.within(unwoken, start, end());
            if (held == 0 || 2 * held < length - Math.max(0, stopped)) return this;
            return new Late(kind, start, length, usual, cpu, stopped, stops, new Around(around.loading(), around.arrived(), around.menu(), around.newLand(), around.land(), 1));
        }
    }

    static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
    static final Stops STOPS = Stops.open();
    private static final long MS = 1_000_000L;

    private final Kind kind;
    private final long lateAfter;
    private final double lateTimes;
    private final long lookAfter;
    private final double lookTimes;
    private final boolean learns;
    private final Supplier<Around> around;
    private final Consumer<Late> judge;

    private volatile Thread thread;
    private volatile long since;
    private volatile double usual;
    private volatile long count;
    private volatile long worked;
    private long cpu;
    private long stopped;
    private long stops;

    private Beat(final Kind kind, final long lateAfter, final double lateTimes, final long lookAfter, final double lookTimes, final double usual, final boolean learns, final Supplier<Around> around, final Consumer<Late> judge) {
        this.kind = kind;
        this.lateAfter = lateAfter;
        this.lateTimes = lateTimes;
        this.lookAfter = lookAfter;
        this.lookTimes = lookTimes;
        this.usual = usual;
        this.learns = learns;
        this.around = around;
        this.judge = judge;
    }

    /** A frame is a hitch when it took 50 ms and three times as long as frames lately do. The watcher looks from 1.6 times on. */
    public static Beat picture(final Supplier<Around> around, final Consumer<Late> judge) {
        return new Beat(Kind.PICTURE, 50 * MS, 3, 20 * MS, 1.6, 16 * MS, true, around, judge);
    }

    /** The world moves every 50 ms. When 100 ms pass, it stood still for the player. */
    public static Beat world(final Supplier<Around> around, final Consumer<Late> judge) {
        return new Beat(Kind.WORLD, 100 * MS, 0, 60 * MS, 0, 50 * MS, false, around, judge);
    }

    /** The end of one beat and the start of the next, called by the thread itself. */
    public void next() {
        final Thread now = Thread.currentThread();
        final long time = System.nanoTime();
        final long began = since;
        final long ran = THREADS.getCurrentThreadCpuTime();
        final long stood = STOPS.time();
        final long times = STOPS.count();
        if (thread != now) thread = now;
        else if (began != 0) ended(began, time - began, ran - cpu, stood - stopped, times - stops);
        cpu = ran;
        stopped = stood;
        stops = times;
        since = System.nanoTime() | 1; // 0 means resting
    }

    private void ended(final long began, final long length, final long ran, final long stood, final long times) {
        count++;
        worked += length;
        // Java counts a stop only after it has let the threads go. On a full computer that can be in the next beat, which was not stopped for longer than it took.
        if (length > lateAfter()) judge.accept(new Late(kind, began, length, (long) usual, ran, STOPS.known() ? Math.min(stood, length) : -1, times, around.get()));
        if (learns) usual += (Math.min(length, 2 * usual) - usual) / 64;
    }

    /** Forgets the beat that runs now, so that a time nobody asked about is not called late. */
    public void drop() {
        since = 0;
    }

    public Kind kind() {
        return kind;
    }

    long lateAfter() {
        return Math.max(lateAfter, (long) (lateTimes * usual));
    }

    long lookAfter() {
        return Math.max(lookAfter, (long) (lookTimes * usual));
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
