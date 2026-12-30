package dev.acemagex.rote.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FireTest {

    /** However it is asked, so much fuel gives so many ticks of work and no more. */
    @Test
    void fuelGivesWhatItIsWorth() {
        for (final int worth : new int[] {50, 100, 1600}) {
            Fire fire = new Fire(0, 3);
            int ticks = 0;
            for (int asked = 0; !fire.cold(); asked++) {
                assertTrue(asked < 1000, "it never goes out");
                final Fire.Drawn d = fire.draw(worth);
                assertTrue(d.ticks() > 0 && d.ticks() <= Fire.SHARE, "a share: " + d);
                ticks += d.ticks();
                fire = d.after();
            }
            assertEquals(3 * worth, ticks);
        }
    }

    @Test
    void aColdOneGivesNothing() {
        assertEquals(new Fire.Drawn(0, new Fire(0, 0)), new Fire(0, 0).draw(0));
        assertEquals(0, new Fire(0, 2).draw(0).ticks(), "what does not burn gives nothing");
    }
}
