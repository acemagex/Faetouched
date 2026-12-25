package dev.acemagex.stint.run;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The numbers drawn for targets on which no stint has begun (0.21.0): one that refuses to begin leaves no record, and touching it
 * again must draw no better ones. Kept in memory only, for as long as the file and all the numbers can hang on ({@code of}: the
 * target, the kind's live numbers, what a workpiece was placed from) are what they were. Plain, so it is tested with no game.
 */
final class Drawn<F, T> {

    /** The most targets remembered; the one asked for longest ago goes first. */
    static final int MAX = 1024;

    private record Kept<F, T>(F file, T of, Map<String, Double> numbers) { }

    private final Map<String, Kept<F, T>> kept = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<String, Kept<F, T>> eldest) {
            return size() > MAX;
        }
    };

    /** The numbers waiting under {@code key} for this very file and target, or else those {@code draw} gives now, which then wait. */
    Map<String, Double> of(final String key, final F file, final T target, final Supplier<Map<String, Double>> draw) {
        final Kept<F, T> k = kept.get(key);
        if (k != null && k.file() == file && k.of().equals(target)) return k.numbers();
        final Map<String, Double> now = Map.copyOf(draw.get());
        if (now.isEmpty()) kept.remove(key);
        else kept.put(key, new Kept<>(file, target, now));
        return now;
    }

    /** The numbers waiting under a key, or none. */
    Map<String, Double> waiting(final String key) {
        final Kept<F, T> k = kept.get(key);
        return k == null ? Map.of() : k.numbers();
    }

    /** Its stint has begun: they stand in its record now. */
    void begun(final String key) {
        kept.remove(key);
    }
}
