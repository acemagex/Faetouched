package dev.acemagex.knack.resolve;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * A least-recently-used cache of resolutions, keyed by a hash of what was resolved and confirmed by a match test, and
 * valid only for the generations it was made under (the set's and Heddle's types'). Generic in the key so plain tests
 * can stand in for an {@code ItemStack}. Thread-safe.
 */
public final class ResolutionCache<K> {

    private final int size;
    private final BiPredicate<K, K> same;
    private final Map<Integer, Entry<K>> map;

    private record Entry<K>(K key, int generation, int types, Resolution resolution) { }

    public ResolutionCache(final int size, final BiPredicate<K, K> same) {
        this.size = size;
        this.same = same;
        this.map = new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<Integer, Entry<K>> eldest) {
                return size() > ResolutionCache.this.size;
            }
        };
    }

    /** The cached resolution, if one was made for a matching key under these generations. */
    public synchronized Optional<Resolution> get(final int hash, final K key, final int generation, final int types) {
        final Entry<K> e = map.get(hash);
        if (e != null && e.generation() == generation && e.types() == types && same.test(e.key(), key)) return Optional.of(e.resolution());
        return Optional.empty();
    }

    /** What was resolved by the old tags is asked again. */
    public synchronized void clear() {
        map.clear();
    }

    public synchronized void put(final int hash, final K key, final int generation, final int types, final Resolution resolution) {
        map.put(hash, new Entry<>(key, generation, types, resolution));
    }
}
