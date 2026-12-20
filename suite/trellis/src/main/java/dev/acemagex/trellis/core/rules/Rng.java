package dev.acemagex.trellis.core.rules;

import java.util.List;
import java.util.Map;

/**
 * The board's random source: SplitMix64 on one long, kept in the checkpoint, so a resumed session draws exactly as the
 * one it was saved from. Not thread-safe; the rules run on one thread.
 */
public final class Rng {

    private long state;

    public Rng(final long state) {
        this.state = state;
    }

    public long state() {
        return state;
    }

    public long nextLong() {
        long z = (state += 0x9E3779B97F4A7C15L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /** In [0, 1). */
    public double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53;
    }

    /** In [0, bound). */
    public int nextInt(final int bound) {
        if (bound <= 0) throw new IllegalArgumentException("bound " + bound);
        return (int) Math.floorMod(nextLong(), (long) bound);
    }

    public <T> T pick(final List<T> from) {
        return from.isEmpty() ? null : from.get(nextInt(from.size()));
    }

    public <T> void shuffle(final List<T> list) {
        for (int i = list.size() - 1; i > 0; i--) {
            final int j = nextInt(i + 1);
            final T k = list.get(i);
            list.set(i, list.get(j));
            list.set(j, k);
        }
    }

    /** A key by its weight; the map's own iteration order decides ties, so callers pass a sorted map. */
    public String pickWeighted(final Map<String, Integer> weights) {
        int total = 0;
        for (final int w : weights.values()) total += w;
        if (total <= 0) return null;
        int r = nextInt(total);
        String last = null;
        for (final Map.Entry<String, Integer> e : weights.entrySet()) {
            last = e.getKey();
            r -= e.getValue();
            if (r < 0) return e.getKey();
        }
        return last;
    }
}
