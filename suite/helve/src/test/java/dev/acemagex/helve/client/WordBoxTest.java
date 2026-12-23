package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The words beside the crosshair stay on the screen. */
class WordBoxTest {

    /** The game's own smallest screen; 1280 by 720 at interface size 3; 1920 by 1080 at 3 and at 1. */
    private static final int[][] SCREENS = {{320, 240}, {426, 240}, {640, 360}, {1920, 1080}};

    @Test
    void aFullRowEndsInsideEveryScreen() {
        for (final int[] s : SCREENS) {
            for (int rows = 1; rows <= 12; rows++) {
                final WordBox b = WordBox.of(s[0], s[1], WordBox.room(s[0]), rows);
                assertTrue(b.x() + b.wide() + 3 <= s[0], s[0] + " wide, " + rows + " rows");
                assertTrue(b.y() - 2 >= 0 && b.y() + b.high() <= s[1], s[1] + " high, " + rows + " rows");
                assertTrue(b.x() > s[0] / 2 + 8, "clear of the crosshair");
            }
        }
    }

    @Test
    void theLongestLineOfTheTrialWrapsOnlyWhereItMust() {
        final int line = 238;   // "Right click to send, left click for another place"
        assertTrue(WordBox.room(426) < line);
        assertTrue(WordBox.room(640) >= line);
    }

    @Test
    void theWordsMiddleIsAtTheCrosshair() {
        assertEquals(180 - 15, WordBox.of(640, 360, 100, 3).y());
    }
}
