package dev.acemagex.effluvia.engine;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Map;
import java.util.TreeMap;

/** The cells waiting for an update, by the game time they are due, and first come first served within one time. */
final class DueQueue {

    private final TreeMap<Long, LongArrayFIFOQueue> byTime = new TreeMap<>();
    private final LongOpenHashSet waiting = new LongOpenHashSet();

    /** A cell already waiting keeps its place: it is moved neither later nor earlier. */
    void add(final long pos, final long due) {
        if (waiting.add(pos)) {
            byTime.computeIfAbsent(due, t -> new LongArrayFIFOQueue()).enqueue(pos);
        }
    }

    boolean hasDue(final long now) {
        return !byTime.isEmpty() && byTime.firstKey() <= now;
    }

    /** Takes out the first cell. Only after {@link #hasDue}. */
    long take() {
        final Map.Entry<Long, LongArrayFIFOQueue> first = byTime.firstEntry();
        final long pos = first.getValue().dequeueLong();
        if (first.getValue().isEmpty()) {
            byTime.remove(first.getKey());
        }
        waiting.remove(pos);
        return pos;
    }

    int size() {
        return waiting.size();
    }
}
