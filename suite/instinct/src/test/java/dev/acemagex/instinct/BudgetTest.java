package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.Budget;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** One sum of time in a tick, shared by all who look for a way. The clock is turned by the looks themselves. */
class BudgetTest {
    private static final long TURN = 30_000;
    private static final long MOST = 1_000_000;

    private long clock;
    private final Budget budget = new Budget(() -> clock, TURN);

    /** A look that needs so many nanoseconds in all, and takes the turn it is given and not one more. */
    private final class Takes implements Budget.Looks {
        final double weight;
        final int every;
        long left;
        long had;
        int turns;
        boolean waits;

        Takes(final long needs, final double weight, final int every) {
            left = needs;
            this.weight = weight;
            this.every = every;
            budget.add(this);
        }

        @Override
        public boolean go(final long nanos) {
            final long now = Math.min(left, nanos);
            clock += now;
            left -= now;
            had += now;
            turns++;
            return left == 0;
        }

        @Override
        public double weight() {
            return weight;
        }

        @Override
        public int every() {
            return every;
        }

        @Override
        public boolean waits() {
            return waits;
        }
    }

    @Test
    void aCrowdIsSpreadOverTicksAndEveryoneComesThrough() {
        final List<Takes> all = new ArrayList<>();
        for (int i = 0; i < 40; i++) all.add(new Takes(300_000, 1, 1));
        int ticks = 0;
        while (budget.waiting() > 0) {
            assertTrue(budget.tick(MOST) <= MOST, "tick " + ticks);
            assertTrue(++ticks < 100, "somebody waits for ever");
        }
        assertEquals(12, ticks); // forty times 0.3 ms, a millisecond in each
        for (final Takes t : all) assertEquals(0, t.left);
    }

    @Test
    void aShortLookDoesNotWaitForTheLongOnesBeforeIt() {
        for (int i = 0; i < 20; i++) new Takes(MOST * 100, 1, 1);
        final Takes quick = new Takes(TURN, 1, 1);
        budget.tick(MOST);
        assertEquals(0, quick.left);
    }

    @Test
    void whoeverWeighsMoreHasLongerTurns() {
        final Takes boss = new Takes(MOST * 1000, 10, 1);
        final Takes common = new Takes(MOST * 1000, 1, 1);
        for (int i = 0; i < 100; i++) budget.tick(MOST);
        assertEquals(10, (double) boss.had / common.had, 1);
    }

    @Test
    void whoeverIsFarOffHasLongTurnsNowAndThenAndOnlyWhatTheOthersLeave() {
        final Takes far = new Takes(MOST * 1000, 1, 10);
        budget.tick(MOST);
        assertEquals(1, far.turns, "the first turn comes at once, and with time to spare there is no second in the same tick");
        assertEquals(10 * TURN, far.had);
        final Takes near = new Takes(MOST * 100, 1, 1);
        for (int i = 0; i < 100; i++) budget.tick(MOST);
        assertEquals(0, near.left, "the near one had all the time there was");
        assertEquals(1, far.turns);
        for (int i = 0; i < 100; i++) budget.tick(MOST);
        assertEquals(11, far.turns);
    }

    @Test
    void withNothingToSpendOneStillHasATurnAndEachInItsTurn() {
        final List<Takes> all = new ArrayList<>();
        for (int i = 0; i < 3; i++) all.add(new Takes(MOST, 1, 1));
        for (int i = 0; i < 6; i++) budget.tick(0);
        for (final Takes t : all) assertEquals(2, t.turns);
    }

    /** Whoever waits for another's look spends nothing, and has its turn as soon as it need not wait any more. One that is far has so few turns that it lets none of them pass. */
    @Test
    void whoeverWaitsLetsItsTurnPass() {
        final Takes waits = new Takes(MOST * 1000, 1, 1);
        final Takes far = new Takes(MOST * 1000, 1, 10);
        final Takes works = new Takes(MOST, 1, 1);
        waits.waits = true;
        far.waits = true;
        budget.tick(MOST);
        assertEquals(0, works.left, "it had all there was");
        for (int i = 0; i < 20; i++) budget.tick(MOST);
        assertEquals(0, waits.turns);
        assertEquals(2, far.turns, "one in ten ticks");
        budget.remove(l -> l == far);
        for (int i = 0; i < 20; i++) assertEquals(0, budget.tick(MOST), "all wait, and the tick ends");
        assertEquals(1, budget.waiting());
        waits.waits = false;
        budget.tick(0);
        assertEquals(1, waits.turns);
    }

    @Test
    void whoeverLeavesHasNoMoreTurns() {
        final Takes gone = new Takes(MOST * 1000, 1, 1);
        final Takes stays = new Takes(MOST * 1000, 1, 1);
        budget.tick(MOST);
        final int had = gone.turns;
        budget.remove(l -> l == gone);
        budget.tick(MOST);
        assertEquals(had, gone.turns);
        assertEquals(1, budget.waiting());
        assertTrue(stays.turns > had);
    }
}
