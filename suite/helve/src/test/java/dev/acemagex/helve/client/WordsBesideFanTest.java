package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The words of a choice stand on the screen, on either side. */
class WordsBesideFanTest {

    @Test
    void aFullRowEndsInsideEveryScreen() {
        for (final int[] s : new int[][] {{426, 240}, {640, 360}, {1920, 1080}}) {
            for (int from = 20; from <= 80; from += 20) {
                final int wide = WordBox.room(s[0], from);
                final WordBox right = WordBox.beside(s[0], s[1], wide, 4, from, false);
                final WordBox left = WordBox.beside(s[0], s[1], wide, 4, from, true);
                assertTrue(right.x() >= s[0] / 2 + from && right.x() + wide + 3 <= s[0], s[0] + " wide, right");
                assertTrue(left.x() - 3 >= 0 && left.x() + wide <= s[0] / 2 - from, s[0] + " wide, left");
            }
        }
    }
}
