package dev.acemagex.wicket.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MoonlightTest {

    private static final int RED = 0, GREEN = 1, BLUE = 2;

    @Test
    void isBlueOutsideAndHasHardlyAColourInside() {
        final double least = 0.35;
        assertTrue(Moonlight.with(0, BLUE, least, 15) > 5 * Moonlight.with(0, RED, least, 15));
        assertTrue(Moonlight.with(0, BLUE, least, 0) < 2 * Moonlight.with(0, RED, least, 0));
        assertTrue(Moonlight.with(0, BLUE, least, 0) < 0.1, "a room keeps the colour of its lamps");
        for (int sky = 1; sky <= 15; sky++) for (final int c : new int[] {RED, GREEN, BLUE}) assertTrue(Moonlight.with(0, c, least, sky) > Moonlight.with(0, c, least, sky - 1));
    }

    /** A lamp outside stays as gold as it is, and nothing gets brighter than bright or darker than it was. */
    @Test
    void leavesWhatIsBright() {
        for (final int c : new int[] {RED, GREEN, BLUE}) {
            assertEquals(1, Moonlight.with(1, c, 1, 15), 1e-9);
            assertEquals(1.2, Moonlight.with(1.2, c, 1, 15), 1e-9);
            for (double had = 0; had <= 1; had += 0.1) for (double least = 0; least <= 1; least += 0.25) {
                final double now = Moonlight.with(had, c, least, 15);
                assertTrue(now >= had && now <= 1 + 1e-9, had + " became " + now);
            }
        }
    }

    @Test
    void isNothingWhereThePlanAsksForNothing() {
        for (int sky = 0; sky <= 15; sky += 5) assertEquals(0.3, Moonlight.with(0.3, BLUE, 0, sky), 1e-9);
    }
}
