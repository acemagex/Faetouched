package dev.acemagex.qualia.compat.emi.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Where the recipe mark goes (0.8.1): off every slot, corners first. */
class MarkPlaceTest {

    @Test
    void anEmptyRecipeTakesTheTopRightCorner() {
        assertArrayEquals(new int[] {104, 0}, MarkPlace.find(112, 18, List.of()));
    }

    @Test
    void emisSmithingLayoutPutsItBetweenTheArrowAndTheOutput() {
        // EMI's smithing recipe: 112 by 18, template, base and addition at x 0, 18, 36, the output at 94; every corner is
        // on a slot (the play stop's fault), so the top edge is scanned from the right: x 86 is the first box clear of 94
        final List<int[]> slots = List.of(new int[] {0, 0, 18, 18}, new int[] {18, 0, 18, 18}, new int[] {36, 0, 18, 18},
                new int[] {94, 0, 18, 18});
        assertArrayEquals(new int[] {86, 0}, MarkPlace.find(112, 18, slots));
    }

    @Test
    void aTakenTopRightFallsToTheTopLeft() {
        assertArrayEquals(new int[] {0, 0}, MarkPlace.find(100, 60, List.of(new int[] {80, 0, 20, 20})));
    }

    @Test
    void aFullRecipeKeepsTheTopRightCorner() {
        assertArrayEquals(new int[] {32, 0}, MarkPlace.find(40, 18, List.of(new int[] {0, 0, 40, 18})));
    }

    @Test
    void aGapInTheMiddleIsFoundWhenEveryEdgeIsTaken() {
        // three rows: the top and bottom rows full, the middle row free from x 10 to 30
        final List<int[]> slots = List.of(new int[] {0, 0, 40, 10}, new int[] {0, 20, 40, 10}, new int[] {0, 10, 10, 10},
                new int[] {30, 10, 10, 10});
        assertArrayEquals(new int[] {22, 10}, MarkPlace.find(40, 30, slots));
    }
}
