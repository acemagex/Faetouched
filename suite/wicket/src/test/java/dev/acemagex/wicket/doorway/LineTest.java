package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LineTest {

    /** Every letter is as wide as every other here. */
    private static String seen(final String all, final int cursor, final int wide) {
        final Line.Seen s = Line.seen(all, cursor, wide, String::length);
        assertTrue(s.from() <= cursor && cursor <= s.to(), "the cursor is in view");
        return all.substring(s.from(), s.to());
    }

    @Test
    void aLongTextIsSeenAboutTheCursor() {
        assertEquals("Willow Vale", seen("Willow Vale", 11, 20));
        assertEquals("w Vale", seen("Willow Vale", 11, 6));
        assertEquals("Willow", seen("Willow Vale", 0, 6));
        assertEquals("Willow", seen("Willow Vale", 6, 6));
        assertEquals("", seen("", 0, 6));
    }

    @Test
    void theNameIsTheColouredPartOfTheFirstLine() {
        final char m = 167;
        assertEquals("Lavender Forest", Line.name("Biome: " + m + "eLavender Forest" + m + "r\nBlock: " + m + "3X=" + m + "b12" + m + "r"));
        assertEquals("minecraft:village_plains", Line.name("Bauwerk: " + m + "5" + m + "ominecraft" + m + "r" + m + "5:village_plains" + m + "r\nMitte: 1"));
        assertEquals("", Line.name("Biome: " + m + "e<N/A>" + m + "r\nBlock: 1"), "not looked up yet");
        assertEquals("", Line.name("Something else\nwith " + m + "ecolour" + m + "r below"));
        assertEquals("", Line.name(""));
    }
}
