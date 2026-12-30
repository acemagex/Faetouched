package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The calibration's last tap (0.11.0, suite/heddle/docs/timing-readout.md): its own attack trigger is swallowed. */
class LastTapTest {

    private static final long MS = 1_000_000L;

    @Test
    void theEndingTapsTriggerIsSwallowedInsideTheWindow() {
        final LastTap t = new LastTap();
        t.mark(1_000 * MS);
        assertTrue(t.swallow(1_000 * MS + 30 * MS), "the click's own trigger, a tick later");
        assertTrue(t.swallow(1_000 * MS + 80 * MS), "the held key's repeat, still inside the window");
    }

    @Test
    void pastTheWindowTheKeyActsAndTheMarkIsForgotten() {
        final LastTap t = new LastTap();
        t.mark(1_000 * MS);
        assertFalse(t.swallow(1_000 * MS + LastTap.WINDOW_NANOS + 1));
        assertFalse(t.swallow(1_000 * MS + 10 * MS), "forgotten once past the window, even for an earlier time");
    }

    @Test
    void noMarkNoSwallowAndClearForgets() {
        final LastTap t = new LastTap();
        assertFalse(t.swallow(5 * MS), "no round ended: the key acts");
        t.mark(5 * MS);
        t.clear();
        assertFalse(t.swallow(6 * MS), "a new round cleared the mark");
    }
}
