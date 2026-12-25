package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The numbers drawn for a target whose stint has not begun (0.21.0): touching it again draws no others. */
class DrawnTest {

    private final Drawn<Object, List<Integer>> drawn = new Drawn<>();
    private final Object file = new Object();
    private int draws;

    private double luck(final String key, final Object of, final List<Integer> target) {
        return drawn.of(key, of, target, () -> Map.of("luck", (double) ++draws)).get("luck");
    }

    @Test
    void askedAgainTheSameNumbersWait() {
        assertEquals(1, luck("a", file, List.of(1, 2)));
        assertEquals(1, luck("a", file, List.of(1, 2)));
        assertEquals(2, luck("b", file, List.of(1, 2)), "another target draws its own");
        assertEquals(Map.of("luck", 1.0), drawn.waiting("a"));
    }

    @Test
    void anotherTargetOrFileDrawsAnew() {
        luck("a", file, List.of(1, 2));
        assertEquals(2, luck("a", file, List.of(1, 2, 3)), "a block was added");
        assertEquals(3, luck("a", new Object(), List.of(1, 2, 3)), "the data was loaded again");
    }

    @Test
    void begunTheyWaitNoLonger() {
        luck("a", file, List.of(1));
        drawn.begun("a");
        assertEquals(Map.of(), drawn.waiting("a"));
        assertEquals(2, luck("a", file, List.of(1)));
    }

    @Test
    void whatWaitsIsNotTheCallersMap() {
        final Map<String, Double> mine = new HashMap<>(Map.of("luck", 7.0));
        drawn.of("a", file, List.of(1), () -> mine);
        mine.put("luck", 9.0);
        assertEquals(Map.of("luck", 7.0), drawn.waiting("a"));
    }

    @Test
    void theOneAskedForLongestAgoGoesFirst() {
        luck("first", file, List.of(1));
        luck("second", file, List.of(1));
        for (int i = 0; i < Drawn.MAX - 2; i++) luck("n" + i, file, List.of(1));
        luck("first", file, List.of(1));
        luck("one more", file, List.of(1));
        assertEquals(Map.of("luck", 1.0), drawn.waiting("first"));
        assertEquals(Map.of(), drawn.waiting("second"));
    }
}
