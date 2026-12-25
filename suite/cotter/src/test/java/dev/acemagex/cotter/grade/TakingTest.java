package dev.acemagex.cotter.grade;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.cotter.grade.Taking.Part;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** What a recipe takes, with wishes such as "4 dye" from places that hold one kind each. */
class TakingTest {

    private static Optional<List<Part>> of(final List<String> kinds, final int[] held, final String... wishes) {
        return Taking.of(held, List.of(wishes), w -> Integer.parseInt(w.split(" ")[0]), (w, place, left) -> kinds.get(place).equals(w.split(" ")[1]));
    }

    @Test
    void eachWishTakesFromTheFirstPlaceThatServesIt() {
        assertEquals(Optional.of(List.of(new Part(1, 1), new Part(0, 2))), of(List.of("wool", "dye", "dye"), new int[] {5, 5, 5}, "1 dye", "2 wool"));
        assertEquals(Optional.of(List.of()), of(List.of("wool"), new int[] {5}));
    }

    @Test
    void whatOneTookIsGoneForTheNext() {
        assertEquals(Optional.of(List.of(new Part(0, 1), new Part(1, 1))), of(List.of("dye", "dye"), new int[] {1, 1}, "1 dye", "1 dye"));
        assertEquals(Optional.of(List.of(new Part(0, 3), new Part(1, 3))), of(List.of("dye", "dye"), new int[] {5, 5}, "3 dye", "3 dye"));
        assertEquals(Optional.empty(), of(List.of("dye"), new int[] {1}, "1 dye", "1 dye"));
    }

    @Test
    void oneWishIsNeverMadeUpFromTwoPlaces() {
        assertEquals(Optional.empty(), of(List.of("dye", "dye"), new int[] {3, 3}, "4 dye"));
        assertEquals(Optional.empty(), of(List.of("wool"), new int[] {3}, "1 dye"));
    }

    @Test
    void whatIsHeldIsOnlyRead() {
        final int[] held = {5};
        of(List.of("dye"), held, "3 dye");
        assertArrayEquals(new int[] {5}, held);
    }
}
