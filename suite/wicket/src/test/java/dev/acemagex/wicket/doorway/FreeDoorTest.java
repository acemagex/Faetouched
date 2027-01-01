package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FreeDoorTest {

    private static final double FRAME = 1 / 60.0;

    private static void run(final FreeDoor d, final boolean goes, final double seconds) {
        for (int i = 0; i < Math.round(seconds / FRAME); i++) d.step(goes, FRAME);
    }

    @Test
    void itFadesInAndStays() {
        final FreeDoor d = new FreeDoor(false, 0);
        assertEquals(0, d.there());
        run(d, false, FreeDoor.COMES / 2);
        assertEquals(0.5, d.there(), 0.05);
        run(d, false, 300);
        assertEquals(1, d.there());
        assertEquals(1, d.size());
    }

    @Test
    void itShrinksToAPoint() {
        final FreeDoor d = new FreeDoor(false, 10);
        assertEquals(1, d.there(), "whoever comes near an old one sees it whole");
        run(d, true, FreeDoor.SHRINKS / 2);
        assertEquals(0.5, d.size(), 0.1);
        assertFalse(d.isGone());
        run(d, true, FreeDoor.SHRINKS);
        assertEquals(0, d.size());
        assertTrue(d.isGone());
    }

    @Test
    void whoeverRunsOnStillLeavesAWholeDoorBehind() {
        final FreeDoor d = new FreeDoor(false, 0);
        run(d, false, 0.36);
        double whole = 0;
        for (double t = 0; t < 3 && !d.isGone(); t += FRAME) {
            d.step(true, FRAME);
            if (d.size() < 1) assertEquals(1, d.there(), "it shrinks only when all of it is there");
            whole = Math.max(whole, d.there());
        }
        assertEquals(1, whole);
        assertTrue(d.isGone(), "and before it leaves the list, 3 seconds after it began to go");
    }

    @Test
    void oneThatWasGoingAlreadyNeverShows() {
        final FreeDoor d = new FreeDoor(true, 0.2);
        run(d, true, 0.5);
        assertEquals(0, d.size());
    }
}
