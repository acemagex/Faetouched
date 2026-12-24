package dev.acemagex.nock.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WordPlaceTest {

    private static final int WIDE = 427;
    private static final int HIGH = 240;

    @Test
    void theMiddleOfAWordIsOverItsPlace() {
        assertEquals(new WordPlace(60, 46), WordPlace.of(WIDE, HIGH, 80, 8, 100, 50));
    }

    @Test
    void aWordStaysOnTheScreen() {
        for (int x = -300; x <= WIDE + 300; x += 7) {
            for (int y = -300; y <= HIGH + 300; y += 7) {
                final WordPlace p = WordPlace.of(WIDE, HIGH, 120, 8, x, y);
                assertTrue(p.x() >= 4 && p.x() + 120 <= WIDE - 4 && p.y() >= 4 && p.y() + 8 <= HIGH - 4, x + " " + y + " gives " + p);
            }
        }
    }

    @Test
    void aWordGoesWhenItsPlaceLeavesTheScreenToTheSide() {
        assertTrue(WordPlace.aside(WIDE, -1) && WordPlace.aside(WIDE, WIDE + 1));
        assertFalse(WordPlace.aside(WIDE, 0) || WordPlace.aside(WIDE, WIDE));
    }

    @Test
    void aWordNeverCoversTheCrosshair() {
        for (int x = 0; x <= WIDE; x++) {
            for (int y = 0; y <= HIGH; y++) {
                final WordPlace p = WordPlace.of(WIDE, HIGH, 60, 8, x, y);
                final boolean over = p.x() < WIDE / 2 + 10 && p.x() + 60 > WIDE / 2 - 10 && p.y() < HIGH / 2 + 10 && p.y() + 8 > HIGH / 2 - 10;
                assertTrue(!over, x + " " + y + " gives " + p);
            }
        }
    }

    @Test
    void aWordMovesToTheSideOfTheCrosshairItWasOn() {
        assertEquals(HIGH / 2 - 10 - 8, WordPlace.of(WIDE, HIGH, 60, 8, WIDE / 2, HIGH / 2 - 3).y());
        assertEquals(HIGH / 2 + 10, WordPlace.of(WIDE, HIGH, 60, 8, WIDE / 2, HIGH / 2 + 3).y());
    }
}
