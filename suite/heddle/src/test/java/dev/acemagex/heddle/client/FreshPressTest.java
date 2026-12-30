package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.input.InputSettings;
import org.junit.jupiter.api.Test;

/**
 * The fresh-press rule (suite/heddle/docs/zone-watches-and-input.md): a press sets the flag, the first call after it takes it, and
 * any further call (a held button's repeats, the second call of a mining press's first tick) finds none until the key
 * goes down again. The game's own calls and the hit need a client: they are the person-only checks.
 */
class FreshPressTest {

    @Test
    void theFirstCallAfterAPressTakesIt() {
        final UseReports r = new UseReports(() -> InputSettings.DEFAULT);
        assertFalse(r.take(), "no press yet");
        r.press();
        assertTrue(r.take(), "the first call after the press");
        assertFalse(r.take(), "a second call in the same press (a repeat, or a mining press's second call)");
        assertFalse(r.take(), "held: still nothing");
        r.press();
        assertTrue(r.take(), "a new press counts again");
    }

    @Test
    void twoPressesBeforeACallCountOnce() {
        final UseReports r = new UseReports(() -> InputSettings.DEFAULT);
        r.press();
        r.press();
        assertTrue(r.take());
        assertFalse(r.take());
    }
}
