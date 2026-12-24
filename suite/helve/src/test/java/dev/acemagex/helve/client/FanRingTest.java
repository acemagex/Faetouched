package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.api.Fan;
import org.junit.jupiter.api.Test;

/** Every choice can be hit, and none is hit for another. */
class FanRingTest {

    @Test
    void lookingAtAChoiceMeansThatOne() {
        for (int n = 1; n <= Fan.MAX_CHOICES; n++) {
            for (int middle = -1; middle < n; middle++) {
                final FanRing r = new FanRing(n, middle);
                assertEquals(n, r.spots().size());
                for (int i = 0; i < n; i++) assertEquals(i, r.at(r.spots().get(i).right(), r.spots().get(i).up()), n + " choices, middle " + middle);
            }
        }
    }

    @Test
    void noPointMeansTwo() {
        for (int n = 2; n <= Fan.MAX_CHOICES; n++) {
            for (int middle = -1; middle <= 0; middle++) {
                final FanRing r = new FanRing(n, middle);
                double nearest = 9;
                for (final FanRing.Spot a : r.spots()) for (final FanRing.Spot b : r.spots()) if (a != b) nearest = Math.min(nearest, Math.hypot(a.right() - b.right(), a.up() - b.up()));
                final FanRing.Spot a = r.spots().get(1);
                double reach = 0;
                while (r.at(a.right() + reach * a.right(), a.up() + reach * a.up()) == 1) reach += 0.001;
                assertTrue(2 * reach * FanRing.RADIUS < nearest, n + " choices: two of them overlap");
            }
        }
    }

    @Test
    void whereItOpensIsNothingUnlessAChoiceLiesThere() {
        assertEquals(-1, new FanRing(9, -1).at(0, 0));
        assertEquals(3, new FanRing(9, 3).at(0, 0));
    }

    @Test
    void theFirstIsAtTheTopAndTheRestFollowClockwise() {
        final FanRing r = new FanRing(4, -1);
        assertEquals(0, r.at(0, FanRing.RADIUS));
        assertEquals(1, r.at(FanRing.RADIUS, 0));
        assertEquals(2, r.at(0, -FanRing.RADIUS));
        assertEquals(3, r.at(-FanRing.RADIUS, 0));
    }

    @Test
    void aSecondClickWhileWalkingMeansWhatTheFirstDid() {
        assertTrue(FanRing.settling(0, 1));
        assertTrue(FanRing.settling(10, Math.cos(Math.toRadians(2.5))), "a hand is never quite still");
        assertFalse(FanRing.settling(11, 1), "after half a second it is where the crosshair is");
        assertFalse(FanRing.settling(1, Math.cos(Math.toRadians(4))), "who turns, chooses");
    }
}
