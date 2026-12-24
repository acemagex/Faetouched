package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Words beside a part stay on the screen wherever the part is seen. */
class WordsBesidePartTest {

    @Test
    void aRowEndsInsideTheScreen() {
        for (final int[] s : new int[][] {{320, 240}, {426, 240}, {640, 360}, {1920, 1080}}) {
            for (int x = -50; x <= s[0] + 50; x += 10) for (int y = -50; y <= s[1] + 50; y += 10) {
                final int wide = WordBox.roomAt(s[0], x);
                final WordBox b = WordBox.at(s[0], s[1], wide, 4, x, y);
                assertTrue(b.x() - 3 >= 0 && b.x() + wide + 3 <= s[0], s[0] + " wide, from " + x);
                assertTrue(b.y() - 2 >= 0 && b.y() + b.high() <= s[1], s[1] + " high, at " + y);
            }
        }
    }

    @Test
    void withRoomTheyStandWhereThePartIs() {
        final WordBox b = WordBox.at(640, 360, 100, 2, 350, 170);
        assertEquals(350, b.x());
        assertEquals(160, b.y());
    }
}
