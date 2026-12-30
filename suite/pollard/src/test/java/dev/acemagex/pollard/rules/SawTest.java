package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SawTest {

    private static final long START = 1_000;

    @Test
    void theTrunkCreaksBeforeTheHingeIsGone() {
        final Saw saw = new Saw(0, 100, START);
        assertEquals(Saw.Wood.HOLDS, saw.wood(START));
        assertEquals(Saw.Wood.HOLDS, saw.wood(START + 75));
        assertEquals(Saw.Wood.CREAKS, saw.wood(START + 76));
        assertEquals(Saw.Wood.CREAKS, saw.wood(START + 99));
        assertEquals(Saw.Wood.GONE, saw.wood(START + 100));
        assertEquals(Saw.Wood.GONE, saw.wood(START + 10_000));
        assertEquals(START + 76, saw.creaks());
        assertEquals(START + 100, saw.gone());
    }

    /** Whoever goes on, now or tomorrow, goes on where it was left. */
    @Test
    void aHoldGoesOnWhereTheLastOneStopped() {
        final Saw first = new Saw(0, 100, START);
        assertEquals(40, first.done(START + 40));
        final Saw next = new Saw(first.done(START + 40), 100, 90_000);
        assertEquals(0.6, next.hinge(90_000), 1e-9);
        assertEquals(90_000 + 36, next.creaks());
        assertEquals(90_000 + 60, next.gone());
        assertEquals(Saw.Wood.HOLDS, next.wood(90_035));
        assertEquals(Saw.Wood.CREAKS, next.wood(90_036));
    }

    @Test
    void theHingeGetsThinnerAndNeverComesBack() {
        final Saw saw = new Saw(10, 100, START);
        double last = 1;
        for (double t = START - 5; t < START + 120; t += 0.25) {
            final double hinge = saw.hinge(t);
            assertTrue(hinge <= last && hinge >= 0, "at " + t + ": " + hinge);
            last = hinge;
        }
        assertEquals(0.9, saw.hinge(START), 1e-9);
        assertEquals(0, last);
        assertEquals(10, saw.done(START - 5), "a clock behind the press undoes nothing");
        assertEquals(100, saw.done(START + 500));
    }

    /** From the thinnest trunk worth it to the thickest there is: longer to saw, and as long a warning. */
    @Test
    void aThickTrunkTakesLongerAndWarnsAsLong() {
        int last = 0;
        for (int radius = 5; radius <= 24; radius++) {
            final int whole = Saw.whole(radius);
            assertTrue(whole > last || whole == 2 * Saw.CREAKS, "radius " + radius);
            last = whole;
            final Saw saw = new Saw(0, whole, START);
            assertEquals(Saw.CREAKS, saw.gone() - saw.creaks());
            assertTrue(saw.creaks() > START, "something to saw before it creaks");
        }
        assertEquals(48, Saw.whole(1));
        assertEquals(70, Saw.whole(10));
        assertEquals(168, Saw.whole(24));
    }

    @Test
    void whatCannotBeIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Saw(0, Saw.CREAKS, 0));
        assertThrows(IllegalArgumentException.class, () -> new Saw(-1, 100, 0));
        assertThrows(IllegalArgumentException.class, () -> new Saw(101, 100, 0));
    }
}
