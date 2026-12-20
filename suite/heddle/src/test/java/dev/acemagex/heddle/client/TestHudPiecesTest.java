package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** 0.17.1 (B-200): the HUD row's test bar is hidden until asked for. */
class TestHudPiecesTest {

    @AfterEach
    void off() {
        TestHudPieces.barShown = false;
    }

    @Test
    void theBarIsHiddenUntilTurnedOn() {
        final TestHudPieces.Bar bar = new TestHudPieces.Bar();
        assertFalse(bar.visible(null), "off at launch: the author's call");
        TestHudPieces.barShown = true;
        assertTrue(bar.visible(null), "/heddle test draw hud on");
    }
}
