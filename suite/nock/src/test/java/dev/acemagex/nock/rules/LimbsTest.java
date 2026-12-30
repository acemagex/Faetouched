package dev.acemagex.nock.rules;

import static dev.acemagex.nock.rules.Wood.F;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class LimbsTest {

    @Test
    void evenLimbsBendAlikeWhateverTheirStiffness() {
        for (final double s : new double[] {0.5, 1, 2}) {
            final Limbs l = Wood.even(s);
            for (int i = 0; i < Limbs.PARTS; i++) assertEquals(1, l.bend(i), 1e-9);
            assertEquals(s, l.weight(), 1e-9);
            assertEquals(1, l.strain(F), 1e-9);
            assertEquals(0, l.unevenness(), 1e-9);
            assertEquals(F.holds(), l.limit(F), 1e-9);
        }
    }

    @Test
    void aStiffPartStaysFlatAndTheOthersBendForIt() {
        final Limbs l = Wood.with(1, 2, 2);
        assertTrue(l.bend(2) < 0.6 && l.bend(3) > 1);
        assertTrue(l.limit(F) < Wood.even(1).limit(F));
    }

    @Test
    void aKinkStrainsMoreThanAFlatPlaceAsFarOff() {
        assertTrue(Wood.with(1, 2, 1 / 1.5).strain(F) > Wood.with(1, 2, 1.5).strain(F));
    }

    @Test
    void aStrokeOnTheFlattestPartNeverMakesTheLimbsWorse() {
        final Random random = new Random(3);
        for (int run = 0; run < 300; run++) {
            Limbs l = Limbs.rough(random, F);
            for (int k = 0; k < 40; k++) {
                final int flat = Wood.flattest(l);
                if (l.bend(flat) > 0.9) break;
                final Limbs next = l.scraped(flat, F);
                assertTrue(next.limit(F) >= l.limit(F) - 1e-9, l + " to " + next);
                assertTrue(next.weight() < l.weight());
                l = next;
            }
        }
    }

    @Test
    void woodOnlyComesOffAndNeverPastTheThinnest() {
        Limbs l = Wood.even(1);
        for (int k = 0; k < 100; k++) {
            final Limbs next = l.scraped(5, F);
            assertTrue(next.stiffness().get(5) <= l.stiffness().get(5));
            for (int i = 0; i < Limbs.PARTS; i++) if (i != 5) assertEquals(1, next.stiffness().get(i));
            l = next;
        }
        assertTrue(l.stiffness().get(5) >= F.thinnest());
        assertSame(l, l.scraped(5, F));
    }

    @Test
    void roughLimbsAreUnevenButTakeTheFirstNotch() {
        final Random random = new Random(1);
        for (int run = 0; run < 5000; run++) {
            final Limbs l = Limbs.rough(random, F);
            assertEquals(F.stiffPlaces(), l.stiffness().stream().filter(s -> s >= F.stiffLeast()).count());
            assertTrue(l.limit(F) - F.creak() >= F.at(1), "the first notch is safe and quiet, the limit is " + l.limit(F) + " for " + l);
            assertTrue(l.limit(F) < F.at(4), "there is work to do, the limit is " + l.limit(F) + " for " + l);
        }
    }

    @Test
    void evenedLimbsKeepTheirWoodAndBendMoreAlike() {
        final Random random = new Random(5);
        for (int run = 0; run < 1000; run++) {
            final Limbs l = Limbs.rough(random, F);
            assertEquals(l, l.evened(0));
            final Limbs some = l.evened(0.3);
            assertEquals(sum(l), sum(some), 1e-9);
            assertTrue(some.unevenness() < l.unevenness() && some.limit(F) > l.limit(F), l + " to " + some);
            assertEquals(Wood.flattest(l), Wood.flattest(some), "the stiffest place is where it was");
            assertEquals(0, l.evened(1).unevenness(), 1e-9);
        }
        assertThrows(IllegalArgumentException.class, () -> Wood.even(1).evened(1.1));
        assertThrows(IllegalArgumentException.class, () -> Wood.even(1).evened(Double.NaN));
    }

    private static double sum(final Limbs l) {
        return l.stiffness().stream().mapToDouble(s -> s).sum();
    }

    @Test
    void refusesWhatIsNoBow() {
        assertThrows(IllegalArgumentException.class, () -> new Limbs(List.of(1.0)));
        assertThrows(IllegalArgumentException.class, () -> Wood.with(1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> Wood.with(1, 0, Double.NaN));
    }

    /** What is left to know of a finished bow is its weight: limbs made from it have that weight, bend alike and bear a full draw. */
    @Test
    void limbsMadeFromAWeightHaveIt() {
        final Figures f = Figures.PLACEHOLDER;
        for (final double weight : new double[] {0.1, 0.5, 1, 1.15, 100}) {
            final Limbs even = Limbs.even(weight);
            assertEquals(weight, even.weight(), 1e-9 * weight);
            assertEquals(0, even.unevenness(), 1e-9);
            assertTrue(new Bow(even, 0, 0).tillered(f), "it takes a string: " + even);
        }
    }
}
