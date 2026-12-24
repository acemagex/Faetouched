package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.PickPhase;
import org.junit.jupiter.api.Test;

/** 0.25.0: what the row {@code stroke-crossing} says of what its handler heard. It judges other mods' crossings, so it must not be fooled. */
class StrokeWatchTest {

    private static StrokeRows.Watch pressed() {
        final StrokeRows.Watch w = new StrokeRows.Watch();
        w.heard(PickPhase.PRESS, false);
        return w;
    }

    @Test
    void oneCancelAfterTheCrossingIsRight() {
        final StrokeRows.Watch w = pressed();
        assertTrue(w.held());
        assertFalse(w.decided(false), "nobody crossed yet");
        w.heard(PickPhase.CANCEL, true);
        assertFalse(w.held());
        assertTrue(w.decided(false), "there and back before the next tick is judged too");
        assertNull(w.wrong());
    }

    @Test
    void aStrokeThatOutlivesTheCrossingIsJudgedAtOnce() {
        final StrokeRows.Watch w = pressed();
        assertTrue(w.decided(true), "a cancel some ticks later may be another's: a new press, a death");
        assertEquals("the stroke is still held after the crossing", w.wrong());
    }

    @Test
    void aCancelBeforeTheCrossingIsNotTheCrossings() {
        final StrokeRows.Watch w = pressed();
        w.heard(PickPhase.CANCEL, false);
        assertTrue(w.decided(true));
        assertTrue(w.wrong().startsWith("the stroke ended before the crossing"), w.wrong());
    }

    @Test
    void anythingElseIsNamed() {
        final StrokeRows.Watch twice = pressed();
        twice.heard(PickPhase.CANCEL, true);
        twice.heard(PickPhase.CANCEL, true);
        assertEquals("the handler heard [PRESS, CANCEL, CANCEL]", twice.wrong());
        final StrokeRows.Watch released = pressed();
        released.heard(PickPhase.RELEASE, true);
        assertEquals("the handler heard [PRESS, RELEASE]", released.wrong());
    }
}
