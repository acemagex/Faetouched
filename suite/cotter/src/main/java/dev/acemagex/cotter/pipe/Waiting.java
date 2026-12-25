package dev.acemagex.cotter.pipe;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ObjIntConsumer;
import java.util.function.ToIntBiFunction;

/**
 * What waits at one open pipe end: millibuckets of each grade, in the order they came. Grades never mix, so each fills a
 * layer of its own. Plain Java over any kind of grade: a plain test holds it to its sums.
 */
final class Waiting<G> {

    private final Map<G, Integer> amounts = new LinkedHashMap<>();

    /**
     * Adds gas, as far as {@code most} for all grades together allows, and gives back what was lost. Where room is short,
     * what other grades have left of less than a layer goes first, the oldest first: such scraps never leave by
     * themselves, and enough of them would shut the end for good. They go only where that lets some of the new gas in.
     */
    int add(final G grade, final int amount, final int layer, final int most) {
        long room = most - total();
        if (room + scraps(grade, layer) <= 0) return amount;
        for (final Iterator<Map.Entry<G, Integer>> it = amounts.entrySet().iterator(); room < amount && it.hasNext();) {
            final Map.Entry<G, Integer> e = it.next();
            if (!scrap(e, grade, layer)) continue;
            room += e.getValue();
            it.remove();
        }
        final int kept = (int) Math.clamp(room, 0L, amount);
        if (kept > 0) amounts.merge(grade, kept, Integer::sum);
        return amount - kept;
    }

    /** What other grades have left of less than a layer. */
    private long scraps(final G grade, final int layer) {
        long sum = 0;
        for (final Map.Entry<G, Integer> e : amounts.entrySet()) if (scrap(e, grade, layer)) sum += e.getValue();
        return sum;
    }

    private static <G> boolean scrap(final Map.Entry<G, Integer> waits, final G grade, final int layer) {
        return waits.getValue() < layer && !waits.getKey().equals(grade);
    }

    /** Offers the whole layers of every grade. {@code medium} answers how much of an offer it took. */
    void offer(final int layer, final ToIntBiFunction<G, Integer> medium) {
        for (final Iterator<Map.Entry<G, Integer>> it = amounts.entrySet().iterator(); it.hasNext();) {
            final Map.Entry<G, Integer> e = it.next();
            final int whole = e.getValue() / layer * layer;
            if (whole == 0) continue;
            final int left = e.getValue() - medium.applyAsInt(e.getKey(), whole);
            if (left > 0) e.setValue(left);
            else it.remove();
        }
    }

    long total() {
        long sum = 0;
        for (final int amount : amounts.values()) sum += amount;
        return sum;
    }

    void each(final ObjIntConsumer<G> what) {
        amounts.forEach(what::accept);
    }

    /** Puts back what was saved, whatever the most is now. */
    void restore(final G grade, final int amount) {
        amounts.merge(grade, amount, Integer::sum);
    }
}
