package dev.acemagex.instinct.way;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;
import java.util.function.Predicate;

/**
 * One sum of time in a tick for everyone who looks for a way. They stand in a line, each in turn goes on for a little, and once the
 * sum is spent the others go on in the next tick, from where the line was left. So a crowd that sets out at once holds nothing up,
 * and a short look is not kept waiting by a long one before it.
 */
public final class Budget {
    /** Someone's look for a way. */
    public interface Looks {
        /** Goes on for about so many nanoseconds; true once it is done, and leaves the line. */
        boolean go(long nanos);

        /** How many turns of a common creature its turn is as long as. */
        default double weight() {
            return 1;
        }

        /**
         * 1 for as many turns as there is time for. Whoever is far from all who could see it says more: it waits until all others are
         * done or the tick is, and has one turn in so many ticks, as many times as long.
         */
        default int every() {
            return 1;
        }

        /** Whether it does nothing with a turn now, since it waits for another's look: its turn passes, and it keeps its place in the line. Whoever is far is not asked: its turns are so few that it would only come later. */
        default boolean waits() {
            return false;
        }
    }

    private static final class Place {
        final Looks who;
        /** The tick of its last turn: long ago for one that had none. */
        int had = Integer.MIN_VALUE / 2;

        Place(final Looks who) {
            this.who = who;
        }
    }

    private final LongSupplier clock;
    private final long turn;
    private final Deque<Place> line = new ArrayDeque<>();
    private int tick;

    /**
     * @param clock nanoseconds
     * @param turn  how many of them one turn of a common creature takes
     */
    public Budget(final LongSupplier clock, final long turn) {
        this.clock = clock;
        this.turn = turn;
    }

    /** Joins the line, at its end. */
    public void add(final Looks who) {
        line.add(new Place(who));
    }

    /** Those leave the line before they are done. */
    public void remove(final Predicate<Looks> which) {
        line.removeIf(p -> which.test(p.who));
    }

    public int waiting() {
        return line.size();
    }

    public void clear() {
        line.clear();
    }

    /**
     * A tick: whoever is in the line goes on, one after another, until so many nanoseconds are spent or all are done. With none to
     * spend one of them still has a short turn, so that nobody waits for ever.
     *
     * @return the nanoseconds it took
     */
    public long tick(final long most) {
        tick++;
        final long begun = clock.getAsLong();
        long spent = 0;
        for (final boolean far : new boolean[] {false, true}) {
            for (int passed = 0; passed < line.size();) {
                final Place p = line.poll();
                final int every = p.who.every();
                if ((far ? tick - p.had < every : every > 1) || every <= 1 && p.who.waits()) {
                    line.add(p);
                    passed++; // once all were passed over there is nobody left
                    continue;
                }
                passed = 0;
                p.had = tick;
                if (!p.who.go(Math.max(1, Math.min((long) (turn * p.who.weight() * every), most - spent)))) line.add(p);
                spent = clock.getAsLong() - begun;
                if (spent >= most) return spent;
            }
        }
        return spent;
    }
}
