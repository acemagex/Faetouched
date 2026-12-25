package net.faetouched.fixes.fix.flywheel;

import java.util.ArrayList;
import java.util.List;

import net.faetouched.fixes.core.FixesMixinPlugin;

/**
 * What Flywheel's helper threads do in this game: {@link #AT_START} at every start, changed while playing by
 * {@link HelperCommand}.
 *
 * <p>Flywheel gives its helpers a low priority. The drawing thread wakes them through a lock they hold themselves for a
 * moment as they fall asleep and wake up. With the processors busy a helper can lose its processor while it has that
 * lock, and the drawing thread then waits until the helper gets another turn.
 *
 * <p>Nothing here starts, stops or replaces a thread, so every state can be set at any moment.
 */
public final class HelperThreads {

    /** The lowest priority at which no frame waited for the lock with all processors busy (fixes/docs/flywheel-helpers.md). */
    public static final int HIGHER_PRIORITY = 7;

    public enum State {
        /** As Flywheel has it. */
        FLYWHEEL("flywheel"),
        /** The helpers work as before, at {@link #HIGHER_PRIORITY}. */
        HIGHER("higher"),
        /** The helpers are never woken: the drawing thread does their work where it would have waited for them. */
        NONE("none");

        private final String word;

        State(String word) {
            this.word = word;
        }

        /** What {@code /flywheel_helpers} calls it. */
        public String word() {
            return word;
        }
    }

    private record Helper(Thread thread, int ownPriority) {
    }

    /**
     * The author's decision (2026-12-24), once one flight had shown it beside spark's stops and without them
     * (fixes/docs/flywheel-helpers.md).
     */
    static final State AT_START = State.HIGHER;

    private static volatile State state = AT_START;
    private static List<Helper> helpers = List.of();

    private HelperThreads() {
    }

    /** Flywheel has started its helpers: each one's own priority is kept, to go back to. */
    public static synchronized void started(List<? extends Thread> threads) {
        final List<Helper> found = new ArrayList<>();
        for (Thread thread : threads) {
            found.add(new Helper(thread, thread.getPriority()));
        }
        helpers = List.copyOf(found);
        setPriorities();
        FixesMixinPlugin.LOG.info("Flywheel has started its helper threads: {}", describe());
    }

    public static synchronized void use(State next) {
        state = next;
        setPriorities();
        FixesMixinPlugin.LOG.info("Flywheel's helper threads: {}", describe());
    }

    private static void setPriorities() {
        for (Helper helper : helpers) {
            helper.thread().setPriority(state == State.HIGHER ? HIGHER_PRIORITY : helper.ownPriority());
        }
    }

    /** Whether a new task wakes the helpers. */
    public static boolean wakes() {
        return state != State.NONE;
    }

    /** How many threads Flywheel cuts its work up for. */
    public static int sharedBy(int flywheels) {
        return state == State.NONE ? 1 : flywheels;
    }

    /** The state and what the threads show of it, in one line. */
    public static synchronized String describe() {
        int alive = 0;
        int lowest = Thread.MAX_PRIORITY;
        int highest = Thread.MIN_PRIORITY;
        for (Helper helper : helpers) {
            if (helper.thread().isAlive()) {
                alive++;
                lowest = Math.min(lowest, helper.thread().getPriority());
                highest = Math.max(highest, helper.thread().getPriority());
            }
        }
        final String now = state.word() + switch (state) {
            case FLYWHEEL -> " (as Flywheel has it)";
            case HIGHER -> " (higher priority)";
            case NONE -> " (not woken: the drawing thread does their work)";
        };
        if (alive == 0) {
            return now + ". Flywheel has started no helper threads yet, or is set to have none.";
        }
        return now + ". " + alive + " threads, priority " + (lowest == highest ? "" + lowest : lowest + " to " + highest) + ".";
    }
}
