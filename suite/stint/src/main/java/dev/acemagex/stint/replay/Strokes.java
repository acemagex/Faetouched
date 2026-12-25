package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.CellReplay.StrokeTally;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** The strokes of one recording, numbered in the order they came, or of one replay: the chips of a stroke share a tally, which bounds their pace. Internal. */
public final class Strokes {

    private final Map<StrokeTally, Integer> numbers = new IdentityHashMap<>();
    private final Map<Integer, StrokeTally> tallies = new HashMap<>();

    int number(final StrokeTally tally) {
        return numbers.computeIfAbsent(tally, t -> numbers.size());
    }

    StrokeTally tally(final int number) {
        return tallies.computeIfAbsent(number, n -> new StrokeTally());
    }
}
