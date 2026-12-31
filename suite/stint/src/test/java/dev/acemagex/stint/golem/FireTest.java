package dev.acemagex.stint.golem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FireTest {

    /** So much fuel burns for so many ticks and no longer. */
    @Test
    void fuelBurnsForWhatItIsWorth() {
        for (final int worth : new int[] {1, 50, 1600}) {
            Fire fire = new Fire(0, 3);
            int ticks = 0;
            for (; !fire.cold(); ticks++) {
                assertTrue(ticks <= 3 * worth, "it never goes out");
                fire = fire.burnt(worth);
            }
            assertEquals(3 * worth, ticks);
        }
    }

    @Test
    void whatDoesNotBurnGoesOut() {
        assertEquals(new Fire(0, 0), new Fire(0, 0).burnt(0));
        assertTrue(new Fire(0, 2).burnt(0).cold());
    }
}
