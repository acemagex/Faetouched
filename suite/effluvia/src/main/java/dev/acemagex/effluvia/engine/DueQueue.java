package dev.acemagex.effluvia.engine;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongMaps;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import java.util.TreeMap;

/**
 * The cells waiting for an update, by the game time they are due, and first come first served within one time. They are
 * also known by chunk: the cells of a chunk that does not tick are set aside until it does, and are saved with it.
 */
final class DueQueue {

    /** A cell brought back is due within this many ticks, whatever its due time says: the world's clock may have been set back. */
    static final int MOST_AHEAD = 24000;

    /** The line. A place in it counts only while {@link #byChunk} says the same of the cell. */
    private final TreeMap<Long, LongArrayFIFOQueue> byTime = new TreeMap<>();
    /** Every waiting cell and when it is due, by chunk. */
    private final Long2ObjectOpenHashMap<Long2LongOpenHashMap> byChunk = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet aside = new LongOpenHashSet();
    private final LongOpenHashSet changed = new LongOpenHashSet();
    private int size;

    /** A cell already waiting keeps its place: it is moved neither later nor earlier. */
    void add(final long pos, final long due) {
        final long chunk = Pos.chunk(pos);
        if (note(chunk, pos, due)) {
            changed.add(chunk);
            line(pos, due);
        }
    }

    private boolean note(final long chunk, final long pos, final long due) {
        final Long2LongOpenHashMap cells = byChunk.computeIfAbsent(chunk, c -> new Long2LongOpenHashMap());
        if (cells.containsKey(pos)) {
            return false;
        }
        cells.put(pos, due);
        size++;
        return true;
    }

    private void line(final long pos, final long due) {
        byTime.computeIfAbsent(due, t -> new LongArrayFIFOQueue()).enqueue(pos);
    }

    boolean hasDue(final long now) {
        while (!byTime.isEmpty() && byTime.firstKey() <= now) {
            final Map.Entry<Long, LongArrayFIFOQueue> first = byTime.firstEntry();
            if (counts(first.getValue().firstLong(), first.getKey())) {
                return true;
            }
            step(first);
        }
        return false;
    }

    private boolean counts(final long pos, final long due) {
        final long chunk = Pos.chunk(pos);
        final Long2LongOpenHashMap cells = byChunk.get(chunk);
        return cells != null && !aside.contains(chunk) && cells.containsKey(pos) && cells.get(pos) == due;
    }

    private long step(final Map.Entry<Long, LongArrayFIFOQueue> first) {
        final long pos = first.getValue().dequeueLong();
        if (first.getValue().isEmpty()) {
            byTime.remove(first.getKey());
        }
        return pos;
    }

    /** Takes out the first cell. Only after {@link #hasDue}. */
    long take() {
        final long pos = step(byTime.firstEntry());
        drop(pos);
        return pos;
    }

    /** Takes a cell out unseen, wherever it waits. */
    void drop(final long pos) {
        final long chunk = Pos.chunk(pos);
        final Long2LongOpenHashMap cells = byChunk.get(chunk);
        if (cells == null || !cells.containsKey(pos)) {
            return;
        }
        cells.remove(pos);
        if (cells.isEmpty()) {
            byChunk.remove(chunk);
        }
        size--;
        changed.add(chunk);
    }

    int size() {
        return size;
    }

    /** When a cell is due, or {@code otherwise} if it is not waiting. */
    long due(final long pos, final long otherwise) {
        return cells(Pos.chunk(pos)).getOrDefault(pos, otherwise);
    }

    // --- By chunk ---

    /** The waiting cells of a chunk, those set aside included, and when each is due. Not to be kept or changed. */
    Long2LongMap cells(final long chunk) {
        final Long2LongMap cells = byChunk.get(chunk);
        return cells == null ? Long2LongMaps.EMPTY_MAP : cells;
    }

    /** The chunks with waiting cells. Not to be kept or changed. */
    LongSet chunks() {
        return byChunk.keySet();
    }

    /** The chunks whose waiting cells are others than when they were last taken out of this set. */
    LongSet changed() {
        return changed;
    }

    /** The cells of a chunk, and any added there later, wait outside the line until {@link #bringBack}. */
    void setAside(final long chunk) {
        aside.add(chunk);
    }

    boolean isAside(final long chunk) {
        return aside.contains(chunk);
    }

    /**
     * Puts the cells of a chunk back in the line. One that is overdue becomes due now, or it would go before every other
     * cell of its world.
     */
    void bringBack(final long chunk, final long now) {
        if (!aside.remove(chunk) || !byChunk.containsKey(chunk)) {
            return;
        }
        for (final Long2LongMap.Entry cell : byChunk.get(chunk).long2LongEntrySet()) {
            cell.setValue(Math.min(Math.max(cell.getLongValue(), now), now + MOST_AHEAD));
            line(cell.getLongKey(), cell.getLongValue());
        }
    }

    /** A cell its chunk was saved with. The chunk is set aside until {@link #bringBack}. */
    void restore(final long pos, final long due) {
        final long chunk = Pos.chunk(pos);
        note(chunk, pos, due);
        setAside(chunk);
    }

    void forget(final long chunk) {
        size -= cells(chunk).size();
        byChunk.remove(chunk);
        aside.remove(chunk);
        changed.remove(chunk);
    }
}
