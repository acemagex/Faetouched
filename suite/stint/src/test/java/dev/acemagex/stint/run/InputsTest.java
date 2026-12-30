package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Which stacks a step's inputs are drawn from (0.14.0). Slots here: 0 oak planks, 1 birch planks, 2 sticks. */
class InputsTest {

    private static final int PLANKS = 0;
    private static final int OAK = 1;

    /** Input 0 takes any planks and input 1 oak planks alone. */
    private static boolean fits(final int input, final int slot) {
        return input == PLANKS ? slot < 2 : slot == 0;
    }

    @Test
    void anInputThatNamesAnItemChoosesBeforeATag() {
        final Inputs.Allotted a = Inputs.allot(new int[] {2, 1}, k -> k == OAK, new int[] {2, 1, 9}, InputsTest::fits);
        assertEquals(-1, a.lacking());
        assertArrayEquals(new int[] {1, 1, 0}, a.taken()[PLANKS]);
        assertArrayEquals(new int[] {1, 0, 0}, a.taken()[OAK]);
    }

    @Test
    void oneStackNeverCountsForTwoInputs() {
        final Inputs.Allotted a = Inputs.allot(new int[] {2, 1}, k -> k == OAK, new int[] {2, 0, 9}, InputsTest::fits);
        assertEquals(PLANKS, a.lacking());
        assertEquals(1, a.have());
    }

    /** 0.21.0, Cantrip's: two staves fit, and the one in the hand lies in the later slot. */
    @Test
    void theHeldStackIsDrawnFromFirst() {
        final List<String> order = Inputs.heldFirst(List.of("staff", "dirt", "held staff", "stick"), 2, List.of("off hand"));
        assertEquals(List.of("held staff", "staff", "dirt", "stick", "off hand"), order);
        final Inputs.Allotted a = Inputs.allot(new int[] {1}, k -> true, new int[] {1, 1, 1, 1, 1}, (k, slot) -> order.get(slot).endsWith("staff"));
        assertArrayEquals(new int[] {1, 0, 0, 0, 0}, a.taken()[0]);
    }

    @Test
    void withNoSlotHeldTheOrderIsTheSlots() {
        assertEquals(List.of("a", "b", "off hand"), Inputs.heldFirst(List.of("a", "b"), -1, List.of("off hand")));
        assertEquals(List.of("a", "b", "off hand"), Inputs.heldFirst(List.of("a", "b"), 2, List.of("off hand")));
        assertEquals(List.of("a", "b", "off hand"), Inputs.heldFirst(List.of("a", "b"), 0, List.of("off hand")));
    }

    @Test
    void anInputThatWantsNoneLacksNone() {
        final Inputs.Allotted a = Inputs.allot(new int[] {0, 0}, k -> false, new int[] {0}, (k, slot) -> true);
        assertEquals(-1, a.lacking());
    }
}
