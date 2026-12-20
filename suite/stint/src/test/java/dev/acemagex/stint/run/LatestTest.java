package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Stint 0.9.0: a live session's views kept to a rate (docs/api-sketch-live-sessions.md, 3.4). */
class LatestTest {

    @Test
    void neverMoreThanTheRateAndNeverLaterThanItsGap() {
        for (final int perSecond : new int[] {1, 3, 4, 7, 10}) {
            final Latest<Integer> l = new Latest<>();
            final int gap = Latest.gap(perSecond);
            final List<Integer> at = new ArrayList<>();
            for (int t = 0; t < 400; t++) {
                l.put(t);
                final Optional<Integer> v = l.due(t, gap);
                if (v.isPresent()) {
                    assertEquals(t, v.get(), "the latest view goes, not an older one");
                    at.add(t);
                }
            }
            for (int from = 0; from + 20 <= 400; from++) {
                final int a = from;
                assertTrue(at.stream().filter(t -> t >= a && t < a + 20).count() <= perSecond, perSecond + " a second, and more went from tick " + from);
            }
            for (int i = 1; i < at.size(); i++) assertEquals(gap, at.get(i) - at.get(i - 1), "a view waits no longer than the gap");
        }
        assertEquals(7, Latest.gap(3), "20 ticks over 3, rounded up");
        assertEquals(3, Latest.gap(7));
    }

    @Test
    void theLastViewIsAlwaysSentOnce() {
        final Latest<String> l = new Latest<>();
        l.put("a");
        assertEquals(Optional.of("a"), l.due(0, 5));
        l.put("b");
        l.put("c");
        assertEquals(Optional.empty(), l.due(4, 5));
        assertEquals(Optional.of("c"), l.due(5, 5));
        assertEquals(Optional.empty(), l.due(50, 5), "nothing new waits");
        assertEquals(Optional.of("c"), l.latest(), "a new watcher is shown the last one");
    }
}
