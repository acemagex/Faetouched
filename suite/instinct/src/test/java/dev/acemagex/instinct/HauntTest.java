package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.core.Haunt;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A guardian file, by the page's own example: what is read, what is refused, and the places that are thought of. */
class HauntTest {
    private static String text() {
        final List<String> b = DocsTest.blocks("data-formats.md", "instinct_guardian");
        assertEquals(1, b.size());
        return b.get(0);
    }

    private static void refused(final String from, final String to, final String says) {
        assertTrue(text().contains(from), from);
        final Haunt.Result r = Haunt.check(text().replace(from, to));
        assertNull(r.haunt());
        assertEquals(1, r.errors().size(), () -> r.errors().toString());
        assertTrue(r.errors().get(0).contains(says), () -> r.errors().toString());
    }

    @Test
    void thePagesExampleIsReadWhole() {
        final Haunt.Result r = Haunt.check(text());
        assertEquals(List.of(), r.errors());
        final Haunt h = r.haunt();
        assertEquals("examplemod:warden", h.creature);
        assertFalse(h.appears);
        assertFalse(h.wards, "who says nothing of wards is not kept away by one");
        assertTrue(Haunt.check(text().replace("\"appears\": false,", "\"appears\": false, \"wards\": true,")).haunt().wards);
        assertEquals(List.of("#minecraft:is_forest"), h.biomes);
        assertEquals(1024, h.square);
        assertEquals(16, h.tries);
        assertEquals(3.5, h.reach);
        assertEquals(6000, h.livedIn);
    }

    @Test
    void aFaultRefusesIt() {
        refused("\"appears\": false,", "", "appears: must be true or false");
        refused("\"appears\": false,", "\"appears\": false, \"wards\": \"no\",", "wards: must be true or false");
        refused("\"square\"", "\"squares\": 5, \"square\"", "there is no \"squares\"");
        refused("\"tries\": 16", "\"tries\": 1.5", "tries: must be a whole number");
        refused("\"ground\": 0.6", "\"ground\": 60", "ground: must be a number from 0 to 1");
        refused("\"#minecraft:is_forest\"", "\"is_forest\"", "biomes[0]");
        refused("\"pits\": 50", "\"pits\": 50, \"pits\": 0", "written twice");
    }

    /** The same places each time, others in another world and another square; and no area in one square touches one in the next. */
    @Test
    void placesKeepTheirDistance() {
        final Haunt h = Haunt.check(text()).haunt();
        assertTrue(h.fits(48));
        assertFalse(h.fits(503.5));
        assertArrayEquals(h.middles(7, -3, 2, 48), h.middles(7, -3, 2, 48));
        assertFalse(java.util.Arrays.equals(h.middles(7, -3, 2, 48), h.middles(8, -3, 2, 48)));
        double least = Double.MAX_VALUE;
        for (int seed = 0; seed < 50; seed++) {
            final int[] one = h.middles(seed, -1, 0, 48);
            final int[] next = h.middles(seed, 0, 0, 48);
            assertEquals(32, one.length);
            for (int i = 0; i < one.length; i += 2) {
                assertTrue(one[i] >= -1024 && one[i] < 0 && one[i + 1] >= 0 && one[i + 1] < 1024, one[i] + ", " + one[i + 1]);
                for (int k = 0; k < next.length; k += 2) least = Math.min(least, Math.hypot(one[i] - next[k], one[i + 1] - next[k + 1]));
            }
        }
        // each home may lie up to 8 blocks from the place that was thought of
        assertTrue(least >= 2 * (48 + 8), "two of them lie " + least + " blocks apart");
    }
}
