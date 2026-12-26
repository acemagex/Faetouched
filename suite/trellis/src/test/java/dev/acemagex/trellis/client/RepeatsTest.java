package dev.acemagex.trellis.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** One press is one click of the tool, however long the button stays down. */
class RepeatsTest {

    /** How many of the game's clicks begin a press, the button down for some ticks and then up. */
    private static int begun(final Repeats r, final int ticks) {
        int out = 0;
        for (int k = 0; k <= ticks; k++) {
            if (k % Repeats.EVERY == 0 && k < ticks && r.anew()) out++;
            r.tick(k < ticks);
        }
        return out;
    }

    @Test
    void aButtonHeldDownIsOnePress() {
        for (final int ticks : new int[] {1, 4, 5, 9, 40}) assertEquals(1, begun(new Repeats(), ticks), ticks + " ticks");
    }

    @Test
    void theNextPressIsANewOne() {
        final Repeats r = new Repeats();
        assertEquals(1, begun(r, 20));
        assertEquals(1, begun(r, 2));
    }

    @Test
    void twoClicksSoonerThanTheGameRepeatsAreTwoPresses() {
        final Repeats r = new Repeats();
        assertTrue(r.anew());
        assertTrue(r.anew(), "within one tick");
        for (int k = 0; k < Repeats.EVERY - 1; k++) r.tick(true);
        assertTrue(r.anew(), "let go and down again between two ticks");
        for (int k = 0; k < Repeats.EVERY; k++) r.tick(true);
        assertFalse(r.anew(), "the game's own repeat");
    }

    @Test
    void theToolTakesAClickOnABlockItWorksAndASneakingOneInTheAir() {
        for (final boolean sneaking : new boolean[] {false, true}) {
            assertTrue(Repeats.works(true, true, sneaking));
            assertFalse(Repeats.works(true, false, sneaking), "a chest keeps its own");
            assertEquals(sneaking, Repeats.works(false, false, sneaking), "the mode changes once for a press");
        }
    }
}
