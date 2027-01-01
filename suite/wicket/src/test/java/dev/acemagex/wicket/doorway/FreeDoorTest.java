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
    void itsPlainStonesGiveWayOnceAllOfItIsThere() {
        final FreeDoor d = new FreeDoor(false, 0);
        double before = 0;
        while (d.there() < 1) {
            d.step(false, FRAME);
            assertEquals(d.there(), d.plain(), "nothing else is there of the stones");
            assertEquals(before, d.plain(), 0.05, "no jump, and none where the others come in under them");
            before = d.plain();
        }
        assertEquals(1, before);
        run(d, false, FreeDoor.SETTLES / 2);
        assertEquals(0.5, d.plain(), 0.1);
        run(d, false, FreeDoor.SETTLES);
        assertEquals(0, d.plain());
        assertEquals(0, new FreeDoor(false, 10).plain(), "an old one has none");
        final FreeDoor own = new FreeDoor(false, 0);
        own.whole();
        assertEquals(0, own.plain(), "nor has one that is whole at once");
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
    void itsMistHasTheLightOfThePlace() {
        assertEquals(1, FreeDoor.mist(0, 1), "under the sky by day");
        assertEquals(0, FreeDoor.mist(0, -0.01), "at night, or in a cave");
        assertEquals(1, FreeDoor.mist(1, 0), 1e-9, "beside a lamp at night");
        assertEquals(FreeDoor.mist(0.5, 0), FreeDoor.mist(0.5, 0.3), "the brighter of the two");
    }

    @Test
    void oneThatWasGoingAlreadyNeverShows() {
        final FreeDoor d = new FreeDoor(true, 0.2);
        run(d, true, 0.5);
        assertEquals(0, d.size());
    }
}
