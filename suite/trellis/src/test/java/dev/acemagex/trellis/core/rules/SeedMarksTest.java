package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.acemagex.trellis.TestData;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Which seeds may be marked to begin a garden with, and when the four may begin it. */
class SeedMarksTest {

    private static final List<String> FOUR = TestData.ids("dewcap", "glimmerbean", "thimbleroot", "hushmoss");
    private static final String BRED = TestData.id("moonbell");

    private static SeedMarks marked(final List<String> species) {
        final SeedMarks m = new SeedMarks();
        for (int k = 0; k < species.size(); k++) m.mark(k, species.get(k));
        return m;
    }

    private static String why(final SeedMarks m, final int socket, final String species) {
        return m.why(socket, species, Set.of(), TestData.data());
    }

    private static String begins(final SeedMarks m, final Set<String> carried) {
        return m.why(12, 12, Set.of(), carried, TestData.data());
    }

    @Test
    void aMarkIsOneKnownSpeciesTheGardenerMayBring() {
        final SeedMarks m = marked(FOUR.subList(0, 1));
        assertNull(why(m, 1, FOUR.get(1)));
        assertEquals("trellis.refuse.socket.hand", why(m, 1, ""));
        assertEquals("trellis.refuse.begin.unknown", why(m, 1, "mypack:nettle"));
        assertEquals("trellis.refuse.begin.different", why(m, 1, FOUR.get(0)));
        assertNull(why(m, 0, FOUR.get(0)), "its own mark is in nobody's way");
        assertEquals("trellis.refuse.begin.locked", why(m, 1, BRED));
        assertNull(m.why(1, BRED, Set.of(BRED), TestData.data()), "one who has won it brings it");
    }

    @Test
    void fourMarksWithTheirSeedsBeginAGarden() {
        final Set<String> all = Set.copyOf(FOUR);
        assertEquals("trellis.refuse.begin.four", begins(marked(FOUR.subList(0, 3)), all));
        final SeedMarks m = marked(FOUR);
        assertNull(begins(m, all));
        assertEquals("trellis.refuse.begin.seeds", begins(m, Set.copyOf(FOUR.subList(1, 4))), "one was put away since");
        assertEquals("trellis.refuse.begin.small", m.why(5, 12, Set.of(), all, TestData.data()));
        m.clear(2);
        assertEquals(List.of(FOUR.get(0), FOUR.get(1), FOUR.get(3)), m.all());
        assertEquals("trellis.refuse.begin.four", begins(m, all));
    }

    @Test
    void aCrossbreedNotWonYetBeginsNothing() {
        final List<String> four = TestData.ids("moonbell", "dewcap", "glimmerbean", "hushmoss");
        assertEquals("trellis.refuse.begin.locked", begins(marked(four), Set.copyOf(four)));
    }
}
