package dev.acemagex.snag;

import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Senses;

/** A made-up computer. Its clock moves only when a test says so, and its game does what the test says, so every run of a test is the same. */
final class Computer implements Senses {

    static final long MS = 1_000_000L;

    /** @param runs whether the game's thread uses a processor meanwhile */
    record Doing(Thread.State state, StackTraceElement[] stack, Look.Holder holder, boolean runs) {
    }

    static final StackTraceElement[] MOD = {new StackTraceElement("com.example.testmod.Machine", "turn", "Machine.java", 10), new StackTraceElement("com.example.testmod.Machine", "tick", "Machine.java", 5)};
    private static final StackTraceElement[] PARKED = {
            new StackTraceElement(null, "java.base", null, "jdk.internal.misc.Unsafe", "park", "Unsafe.java", -2),
            new StackTraceElement(null, "java.base", null, "java.util.concurrent.locks.LockSupport", "parkNanos", "LockSupport.java", 269), MOD[0], MOD[1]};

    static final Doing WORKS = new Doing(Thread.State.RUNNABLE, MOD, null, true);
    static final Doing WAITS = new Doing(Thread.State.TIMED_WAITING, PARKED, null, false);
    static final Doing AT_A_LOCK = new Doing(Thread.State.BLOCKED, MOD, new Look.Holder("Test helper #3", Thread.State.RUNNABLE, MOD), false);

    /** An odd number: a beat marks its start with an odd one, since 0 means none, and so its lengths come out even. */
    private long now = 5_000_000 * MS + 1;
    private long ran;
    private long stopped;
    private long stops;
    private int looks;
    Doing doing = WORKS;
    String asker;

    /** Time in which everybody gets what they need. */
    void pass(final long time) {
        now += time;
        if (doing.runs) ran += time;
    }

    /** Java stops every thread, Snag's too. */
    void stop(final long time) {
        now += time;
        stopped += time;
        stops++;
    }

    /** Other programs have all the processors: nobody here runs, Snag's threads neither. */
    void starve(final long time) {
        now += time;
    }

    int looks() {
        return looks;
    }

    @Override
    public long now() {
        return now;
    }

    @Override
    public long ran() {
        return ran;
    }

    @Override
    public boolean exact() {
        return true;
    }

    @Override
    public boolean tellsStops() {
        return true;
    }

    @Override
    public long stopped() {
        return stopped;
    }

    @Override
    public long stops() {
        return stops;
    }

    @Override
    public String asker() {
        return asker;
    }

    @Override
    public Look look(final Thread thread, final long at) {
        looks++;
        return new Look(at, doing.state, doing.stack, doing.holder);
    }

    @Override
    public Look glance(final Thread thread, final long at) {
        looks++;
        return new Look(at, doing.state, doing.stack, null);
    }
}
