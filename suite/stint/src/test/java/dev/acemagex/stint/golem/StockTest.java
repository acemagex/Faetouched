package dev.acemagex.stint.golem;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.golem.Stock.Lot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StockTest {

    private static final List<Lot> CHEST = List.of(new Lot("stick", 1), new Lot("", 0), new Lot("flint", 3), new Lot("stick", 5));

    @Test
    void takesExactlyWhatIsNeededFromAsManySlotsAsItLiesIn() {
        final Stock.Plan plan = Stock.plan(CHEST, List.of(new Lot("stick", 4), new Lot("flint", 1)));
        assertTrue(plan.lacks().isEmpty());
        assertArrayEquals(new int[] {1, 0, 1, 3}, plan.take());
    }

    @Test
    void takesNothingWhenOneThingIsMissing() {
        final Stock.Plan plan = Stock.plan(CHEST, List.of(new Lot("stick", 2), new Lot("flint", 5)));
        assertEquals(Optional.of(new Lot("flint", 2)), plan.lacks());
        assertArrayEquals(new int[4], plan.take());
    }

    /** Two steps that use the same thing do not count it twice. */
    @Test
    void theSameThingNeededTwiceIsThereTwice() {
        assertEquals(Optional.of(new Lot("flint", 1)), Stock.plan(CHEST, List.of(new Lot("flint", 2), new Lot("flint", 2))).lacks());
        assertArrayEquals(new int[] {0, 0, 3, 0}, Stock.plan(CHEST, List.of(new Lot("flint", 2), new Lot("flint", 1))).take());
    }
}
