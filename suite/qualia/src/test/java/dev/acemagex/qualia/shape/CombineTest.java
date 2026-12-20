package dev.acemagex.qualia.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Combines;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Shape;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The ordered combine rules over any number of portions, rounding once, and the minimum share. */
class CombineTest {

    private static List<Portion> p(final long... valueAmount) {
        final java.util.ArrayList<Portion> out = new java.util.ArrayList<>();
        for (int i = 0; i < valueAmount.length; i += 2) out.add(new Portion((int) valueAmount[i], valueAmount[i + 1]));
        return out;
    }

    @Test
    void weightedIsTheAmountWeightedMeanRoundedDownOnce() {
        assertEquals(70, Combines.weighted(p(60, 1, 80, 1)));
        assertEquals(66, Combines.weighted(p(60, 2, 80, 1)), "66.67 rounds down");
        assertEquals(60, Combines.weighted(p(60, 1000, 80, 0)));
        assertEquals(1, Combines.weighted(p(1, 1, 2, 1)), "a weighted average of levels 1 and 2 is 1 (1.5 down)");
        assertEquals(2, Combines.weighted(p(1, 1, 2, 1, 3, 1)), "three inputs at once: (1+2+3)/3 = 2; a pairwise fold would give 1");
    }

    @Test
    void weightedFloorsBelowZero() {
        assertEquals(-3, Combines.weighted(p(-3, 1, -2, 1)), "-2.5 lands on -3, not -2");
        assertEquals(-1, Combines.weighted(p(-1, 1, 0, 1)));
    }

    @Test
    void weightedWithAmountsPastALong() {
        final long big = Long.MAX_VALUE / 2;
        assertEquals(100, Combines.weighted(p(100, big, 100, big)), "exact even when the products pass a long");
        assertEquals(49, Combines.weighted(p(0, big, 100, big - 1)));
        assertEquals(-51, Combines.weighted(p(-100, big, 0, big - 1)), "and floored below zero there too");
    }

    @Test
    void everyAmountZeroGivesThePlainMean() {
        assertEquals(70, Combines.weighted(p(60, 0, 80, 0)));
        assertEquals(-3, Combines.weighted(p(-3, 0, -2, 0)));
        assertEquals(60, Combines.lowest(p(60, 0, 80, 0), 10), "a share is met by every side when the total is 0");
    }

    @Test
    void lowestAndHighestWithNoShareIgnoreAmounts() {
        assertEquals(60, Combines.lowest(p(60, 1, 80, 1000), 0));
        assertEquals(80, Combines.highest(p(60, 1000, 80, 1), 0));
    }

    @Test
    void negativeAmountsAndNoPortionsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Portion(1, -1));
        assertThrows(IllegalArgumentException.class, () -> Combines.weighted(List.of()));
    }

    @Test
    void theShareIsAWholeNumberComparison() {
        assertFalse(Combines.meetsShare(9, 100, 10), "9 of 100 is under 10%");
        assertTrue(Combines.meetsShare(10, 100, 10), "10 of 100 meets 10% exactly");
        assertTrue(Combines.meetsShare(0, 100, 0), "no share is always met");
        assertTrue(Combines.meetsShare(Long.MAX_VALUE / 10 + 1, Long.MAX_VALUE, 10), "exact past a long: just over a tenth");
        assertFalse(Combines.meetsShare(Long.MAX_VALUE / 10, Long.MAX_VALUE, 10), "the tenth rounded down is just under");
    }

    @Test
    void lowestWithAShare() {
        assertEquals(80, Combines.lowest(p(20, 9, 80, 91), 10), "a low side just under the share does not count");
        assertEquals(20, Combines.lowest(p(20, 10, 80, 90), 10), "exactly at the share it does");
        assertEquals(20, Combines.lowest(p(20, 5, 20, 5, 80, 90), 10), "two small sides at the same low value together reach the share");
    }

    @Test
    void lowestWalksUpToTheValueThatCompletesTheShare() {
        // 4 at 20, 4 at 30: at 20 the amount at or below is 4 (under 10 of 100); at 30 it is 8 (under); at 80 it is 100
        assertEquals(80, Combines.lowest(p(20, 4, 30, 4, 80, 92), 10));
        // 6 at 20, 6 at 30: at 20, 6 (under); at 30, 12 (meets): the answer is 30
        assertEquals(30, Combines.lowest(p(20, 6, 30, 6, 80, 88), 10));
    }

    @Test
    void highestWithAShare() {
        assertEquals(20, Combines.highest(p(80, 9, 20, 91), 10), "a high side just under the share does not count");
        assertEquals(80, Combines.highest(p(80, 10, 20, 90), 10), "exactly at the share it does");
        assertEquals(70, Combines.highest(p(80, 6, 70, 6, 20, 88), 10), "several small high sides together reach it");
    }

    @Test
    void anOrderedShapeCombinesThroughItsRuleAndRefusesAShareOnWeighted() {
        final Shape s = PercentageShape.parse(TestQualia.json("{}")).getOrThrow();
        assertEquals(2, s.combine(Combining.of("weighted"), p(1, 1, 2, 1, 3, 1)));
        assertEquals(30, s.combine(new Combining("lowest", 10), p(20, 6, 30, 6, 80, 88)));
        assertFalse(s.allowsMinShare("weighted"));
        assertTrue(s.allowsMinShare("lowest"));
        assertThrows(IllegalArgumentException.class, () -> s.combine(new Combining("weighted", 10), p(1, 1)));
        assertThrows(IllegalArgumentException.class, () -> s.combine(Combining.of("union"), p(1, 1)));
    }

    @Test
    void combiningChecksItsShare() {
        assertThrows(IllegalArgumentException.class, () -> new Combining("union", 51));
        assertThrows(IllegalArgumentException.class, () -> new Combining("union", -1));
        assertEquals(0, Combining.of("union").minShare());
    }
}
