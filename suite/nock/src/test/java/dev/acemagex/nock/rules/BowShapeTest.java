package dev.acemagex.nock.rules;

import static dev.acemagex.nock.rules.Wood.F;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.nock.rules.BowShape.Spot;
import org.junit.jupiter.api.Test;

/** What the eye is given to go by. */
class BowShapeTest {

    /** How far a part turns from its root to its end, in degrees. */
    private static double turn(final Limbs l, final int part, final double draw) {
        final int side = part < Limbs.A_LIMB ? -1 : 1;
        final Spot[] s = BowShape.limb(l, side, draw);
        final int at = part % Limbs.A_LIMB * BowShape.PIECES;
        return Math.toDegrees(s[at + BowShape.PIECES].lean() - s[at].lean());
    }

    @Test
    void aBowAtRestIsStraight() {
        for (final int side : new int[] {-1, 1}) for (final Spot s : BowShape.limb(Wood.with(1, 2, 2), side, 0)) assertEquals(0, s.y(), 1e-9);
    }

    @Test
    void anEvenBowIsTheSameOnBothSidesAndCurvesEvenly() {
        final Limbs l = Wood.even(1);
        final Spot[] left = BowShape.limb(l, -1, 0.7);
        final Spot[] right = BowShape.limb(l, 1, 0.7);
        for (int i = 0; i < BowShape.POINTS; i++) {
            assertEquals(-left[i].x(), right[i].x(), 1e-9);
            assertEquals(left[i].y(), right[i].y(), 1e-9);
        }
        for (int part = 1; part < Limbs.PARTS; part++) assertEquals(turn(l, 0, 0.7), turn(l, part, 0.7), 1e-9);
    }

    @Test
    void aFlatPlaceAndAKinkShowAtTheFirstNotch() {
        assertTrue(turn(Wood.with(1, 2, 1.4), 2, F.at(1)) < 0.6 * turn(Wood.with(1, 2, 1.4), 1, F.at(1)), "flat");
        assertTrue(turn(Wood.with(1, 2, 0.7), 2, F.at(1)) > 1.6 * turn(Wood.with(1, 2, 0.7), 1, F.at(1)), "kinked");
        assertTrue(turn(Wood.even(1), 1, F.at(1)) >= 6, "an even bow visibly bends there too");
    }

    @Test
    void theTipsNeverReachTheStringsHook() {
        for (double draw = 0; draw <= 1.001; draw += 0.05) {
            for (int part = 0; part < Limbs.PARTS; part++) {
                for (final double its : new double[] {0.4, 1, 2.4}) {
                    for (final int side : new int[] {-1, 1}) {
                        final Spot[] s = BowShape.limb(Wood.with(1, part, its), side, draw);
                        assertTrue(Math.abs(s[BowShape.POINTS - 1].x()) > 0.25, "a limb folds onto the stick");
                    }
                }
            }
        }
    }

    @Test
    void theStringGoesDownNotchByNotch() {
        double last = BowShape.hook(0);
        for (int n = 1; n <= F.notches(); n++) {
            assertTrue(BowShape.hook(F.at(n)) - last > 0.1);
            last = BowShape.hook(F.at(n));
        }
    }
}
