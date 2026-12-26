package dev.acemagex.heddle.client.effect;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Heddle 0.26.0: when a layer lets fewer sprites go. */
class EffectBudgetTest {

    @Test
    void fewerAsTheCapComesNear() {
        assertEquals(1, EffectBudget.share(0, 4000, 0, 5));
        assertEquals(1, EffectBudget.share(3000, 4000, 0, 5), "up to three quarters nothing is held back");
        assertEquals(0.5F, EffectBudget.share(3500, 4000, 0, 5), 1.0E-4F);
        assertEquals(0, EffectBudget.share(4000, 4000, 0, 5));
        assertEquals(0, EffectBudget.share(5000, 4000, 0, 5), "never below none");
        assertEquals(0, EffectBudget.share(0, 0, 0, 5), "a cap of 0 shows none");
    }

    @Test
    void aMomentsMostIsSharedOutAndNothingOfItLost() {
        assertArrayEquals(new int[] {100, 100}, EffectBudget.shares(200, new int[] {2000, 2000}));
        assertArrayEquals(new int[] {170, 30}, EffectBudget.shares(200, new int[] {2000, 30}), "what one leaves goes to the other");
        assertArrayEquals(new int[] {10, 20}, EffectBudget.shares(200, new int[] {10, 20}), "none gets more than its own");
        assertArrayEquals(new int[] {33, 33, 34}, EffectBudget.shares(100, new int[] {500, 500, 500}));
        assertArrayEquals(new int[] {0, 0}, EffectBudget.shares(0, new int[] {5, 5}));
        assertArrayEquals(new int[0], EffectBudget.shares(200, new int[0]));
    }

    @Test
    void fewerFarAwayAndWhenAskedTo() {
        assertEquals(0.5F, EffectBudget.share(0, 4000, 0, 60));
        assertEquals(0, EffectBudget.share(0, 4000, 0, 100));
        assertEquals(0.5F, EffectBudget.share(0, 4000, 1, 5));
        assertEquals(0.2F, EffectBudget.share(0, 4000, 2, 5));
        assertEquals(0.1F, EffectBudget.share(0, 4000, 2, 60), 1.0E-6F);
    }
}
