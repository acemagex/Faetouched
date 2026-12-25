package net.faetouched.fixes.fix.structurify;

import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fix {@code structurify_height_cache}. Structurify 2.0.43 remembers the terrain heights structures ask for, up to
 * 16,384 per thread, in {@code ChunkGeneratorHeightCache}. Each entry's key holds the chunk being made, the generator
 * and the world's random state. The keys compare those three by identity, so an entry only ever answers for the very
 * chunk object it was made for, yet it keeps that chunk and all its blocks in memory until 16,384 newer entries push it
 * out. Every world generation thread does this for itself: gigabytes of finished chunks (Structurify's issue 98).
 *
 * <p>This is the same cache, with the same size and the same order of forgetting, whose entries hold the three weakly.
 * An entry whose chunk is gone keeps its place in the order until it is pushed out as before, and matches nothing. So
 * every question gets the same answer, found or not found, that Structurify's own cache would give: the land made is
 * the same.
 *
 * <p>Not safe for several threads at once: {@link #ofThisThread} gives each its own, as Structurify does.
 */
public final class WeakHeightCache {

    /** Structurify's own size. */
    static final int MAX_ENTRIES = 16_384;

    private static final ThreadLocal<WeakHeightCache> THREADS = ThreadLocal.withInitial(() -> new WeakHeightCache(MAX_ENTRIES));

    private final Map<Object, Integer> heights;

    // The references of the last entry stored. One chunk stores many heights in a row, and they share these, so
    // the garbage collector has one reference per chunk to look at and not one per height.
    private WeakReference<Object> lastGenerator = new WeakReference<>(null);
    private WeakReference<Object> lastAccessor = new WeakReference<>(null);
    private WeakReference<Object> lastRandomState = new WeakReference<>(null);

    WeakHeightCache(final int maxEntries) {
        this.heights = new LinkedHashMap<>(maxEntries, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(final Map.Entry<Object, Integer> eldest) {
                return size() > maxEntries;
            }
        };
    }

    public static WeakHeightCache ofThisThread() {
        return THREADS.get();
    }

    /** The height stored for exactly these objects, or null. */
    public Integer get(final Object generator, final int x, final int z, final Object heightmapType,
            final Object accessor, final Object randomState) {
        return heights.get(new Question(generator, x, z, heightmapType, accessor, randomState));
    }

    public void put(final Object generator, final int x, final int z, final Object heightmapType,
            final Object accessor, final Object randomState, final int height) {
        final Question question = new Question(generator, x, z, heightmapType, accessor, randomState);
        if (heights.replace(question, height) != null) {
            return;
        }
        lastGenerator = sharedReference(lastGenerator, generator);
        lastAccessor = sharedReference(lastAccessor, accessor);
        lastRandomState = sharedReference(lastRandomState, randomState);
        heights.put(new Entry(question.hash, x, z, heightmapType, lastGenerator, lastAccessor, lastRandomState), height);
    }

    int size() {
        return heights.size();
    }

    private static WeakReference<Object> sharedReference(final WeakReference<Object> last, final Object object) {
        return last.refersTo(object) ? last : new WeakReference<>(object);
    }

    /**
     * What is asked for. It lives for one call only, so it may hold the objects themselves. {@code HashMap} asks the
     * key it is given whether it equals a stored one, never the other way round.
     */
    private static final class Question {

        private final Object generator;
        private final int x;
        private final int z;
        private final Object heightmapType;
        private final Object accessor;
        private final Object randomState;
        private final int hash;

        private Question(final Object generator, final int x, final int z, final Object heightmapType,
                final Object accessor, final Object randomState) {
            this.generator = generator;
            this.x = x;
            this.z = z;
            this.heightmapType = heightmapType;
            this.accessor = accessor;
            this.randomState = randomState;
            int mixed = System.identityHashCode(generator);
            mixed = 31 * mixed + x;
            mixed = 31 * mixed + z;
            mixed = 31 * mixed + System.identityHashCode(heightmapType);
            mixed = 31 * mixed + System.identityHashCode(accessor);
            mixed = 31 * mixed + System.identityHashCode(randomState);
            this.hash = mixed;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(final Object other) {
            return other instanceof Entry entry
                    && entry.x == x
                    && entry.z == z
                    && entry.heightmapType == heightmapType
                    && entry.accessor.refersTo(accessor)
                    && entry.generator.refersTo(generator)
                    && entry.randomState.refersTo(randomState);
        }
    }

    /** A stored key. Two of them are equal only if they are one: {@link #put} looks for an equal one first. */
    private static final class Entry {

        private final int hash;
        private final int x;
        private final int z;
        private final Object heightmapType;
        private final WeakReference<Object> generator;
        private final WeakReference<Object> accessor;
        private final WeakReference<Object> randomState;

        private Entry(final int hash, final int x, final int z, final Object heightmapType,
                final WeakReference<Object> generator, final WeakReference<Object> accessor,
                final WeakReference<Object> randomState) {
            this.hash = hash;
            this.x = x;
            this.z = z;
            this.heightmapType = heightmapType;
            this.generator = generator;
            this.accessor = accessor;
            this.randomState = randomState;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(final Object other) {
            return this == other;
        }
    }
}
