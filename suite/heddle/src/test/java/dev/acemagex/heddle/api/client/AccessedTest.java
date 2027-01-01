package dev.acemagex.heddle.api.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

/** When a station speaks (0.37.0): the author's answer of 2027-01-01, a click or a closer look, and 3 seconds after looking away. */
class AccessedTest {

    private final Accessed<String> in = new Accessed<>();

    private void look(final String at, final int ticks) {
        for (int i = 0; i < ticks; i++) in.tick(Optional.ofNullable(at));
    }

    @Test
    void aLookAloneBringsUpNothing() {
        look("stand", 1000);
        assertFalse(in.at("stand"));
    }

    @Test
    void onceTouchedItSpeaksForAsLongAsItIsLookedAt() {
        in.touch("stand");
        look("stand", 1000);
        assertTrue(in.at("stand"));
        assertFalse(in.at("block"), "another station was not touched");
    }

    @Test
    void itIsSilentThreeSecondsAfterTheLastLook() {
        assertEquals(3 * 20, Accessed.LINGER);
        in.touch("stand");
        look(null, Accessed.LINGER - 1);
        assertTrue(in.at("stand"), "a glance aside takes nothing away");
        look("stand", 1);
        look("block", Accessed.LINGER - 1);
        assertTrue(in.at("stand"), "the time begins anew with each look");
        look("block", 1);
        assertFalse(in.at("stand"));
        look("stand", 1);
        assertFalse(in.at("stand"), "looking back is no new click");
    }

    @Test
    void twoStationsWorkedByTurnsBothSpeak() {
        in.touch("stand");
        look("block", 20);
        in.touch("block");
        look("stand", 20);
        assertTrue(in.at("stand") && in.at("block"));
        in.clear();
        assertFalse(in.at("stand") || in.at("block"));
    }
}
