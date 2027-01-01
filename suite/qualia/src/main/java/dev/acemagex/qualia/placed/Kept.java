package dev.acemagex.qualia.placed;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.qualia.value.QualiaValues;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/**
 * The values of the placed blocks of one chunk (0.12.0), beside its blocks and saved with them: place in the chunk to
 * {@link Entry}. A chunk without such a block has none of these at all.
 *
 * <p>Equal entries are one object in memory and one line in the save, so a place costs its number and a reference. Every
 * method is synchronized: a mod may write a chunk to the disk on a thread of its own.
 *
 * @param <B> the block; the game's own in play, anything in a test
 */
public final class Kept<B> {

    /** The saved form's format: read and written. */
    public static final int FORMAT = 1;
    /** Added to a height, so that the lowest one the game allows is not below 0. */
    private static final int LOWEST = 2048;

    /**
     * What is kept for one place.
     *
     * @param block the block as it was placed
     * @param each  the values of each item that went into it, in that order: one, or more for slabs and candles. An item
     *              without values is not among them
     */
    public record Entry<B>(B block, List<QualiaValues> each) {

        public Entry {
            if (each.isEmpty()) throw new IllegalArgumentException("nothing to keep for " + block);
            each = List.copyOf(each);
        }

        /** The same place with one more item in it. */
        public Entry<B> and(final QualiaValues more) {
            final List<QualiaValues> all = new ArrayList<>(each);
            all.add(more);
            return new Entry<>(block, all);
        }
    }

    /** Asks whether an entry is out of date. */
    @FunctionalInterface
    public interface Stale<B> {
        boolean test(int at, Entry<B> entry);
    }

    private final Int2ObjectOpenHashMap<Entry<B>> places = new Int2ObjectOpenHashMap<>();
    private final Map<Entry<B>, Entry<B>> shared = new HashMap<>();

    /** A place in its chunk as one number; the chunk's own position is not in it. */
    public static int at(final int x, final int y, final int z) {
        return y + LOWEST << 8 | (z & 15) << 4 | x & 15;
    }

    public static int x(final int at) {
        return at & 15;
    }

    public static int y(final int at) {
        return (at >>> 8) - LOWEST;
    }

    public static int z(final int at) {
        return at >>> 4 & 15;
    }

    /** What is kept for a place, or null. */
    public synchronized Entry<B> get(final int at) {
        return places.get(at);
    }

    /** Keeps an entry for a place, or nothing (null); says whether that changed anything. */
    public synchronized boolean put(final int at, final Entry<B> entry) {
        if (entry == null) return places.remove(at) != null;
        // Entries nobody has any more are let go of now and then: what is shared afterwards begins anew.
        if (shared.size() > places.size() + 16) shared.clear();
        final Entry<B> one = shared.computeIfAbsent(entry, e -> e);
        return places.put(at, one) != one;
    }

    public synchronized boolean removeIf(final Stale<B> stale) {
        return places.int2ObjectEntrySet().removeIf(e -> stale.test(e.getIntKey(), e.getValue()));
    }

    public synchronized boolean isEmpty() {
        return places.isEmpty();
    }

    public synchronized int size() {
        return places.size();
    }

    // ---------- the saved form ----------

    private record SavedEntry(ResourceLocation block, List<QualiaValues> each) {
        static final Codec<SavedEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(SavedEntry::block),
                QualiaValues.CODEC.listOf(1, Integer.MAX_VALUE).fieldOf("each").forGetter(SavedEntry::each)).apply(i, SavedEntry::new));
    }

    private record Saved(int format, List<SavedEntry> entries, int[] at, int[] which) {
        private static final Codec<int[]> NUMBERS = Codec.INT_STREAM.xmap(java.util.stream.IntStream::toArray, Arrays::stream);
        static final Codec<Saved> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("format").forGetter(Saved::format),
                SavedEntry.CODEC.listOf().fieldOf("entries").forGetter(Saved::entries),
                NUMBERS.fieldOf("at").forGetter(Saved::at),
                NUMBERS.fieldOf("which").forGetter(Saved::which)).apply(i, Saved::new));
    }

    /**
     * {@code {format: 1, entries: [{block, each: [values, ...]}], at: [I; ...], which: [I; ...]}}: each place, and which
     * entry is its own. A block that is not in the game any more takes its places with it; a newer format is an error.
     *
     * @param known a block by its ID, or empty
     */
    public static <B> Codec<Kept<B>> codec(final Function<ResourceLocation, Optional<B>> known, final Function<B, ResourceLocation> id) {
        return Saved.CODEC.flatXmap(s -> read(s, known), k -> DataResult.success(k.write(id)));
    }

    private static <B> DataResult<Kept<B>> read(final Saved s, final Function<ResourceLocation, Optional<B>> known) {
        if (s.format() > FORMAT) return DataResult.error(() -> "qualia:placed format " + s.format() + " is newer than this version of Qualia reads (format " + FORMAT + "): it was saved by a newer Qualia");
        if (s.format() < 1) return DataResult.error(() -> "qualia:placed format " + s.format() + " is not a format");
        if (s.at().length != s.which().length) return DataResult.error(() -> "qualia:placed has " + s.at().length + " places and " + s.which().length + " entries for them");
        final List<Optional<Entry<B>>> entries = s.entries().stream().map(e -> known.apply(e.block()).map(b -> new Entry<>(b, e.each()))).toList();
        final Kept<B> kept = new Kept<>();
        for (int i = 0; i < s.at().length; i++) {
            final int which = s.which()[i];
            if (which < 0 || which >= entries.size()) return DataResult.error(() -> "qualia:placed names entry " + which + " of " + entries.size());
            final int at = s.at()[i];
            entries.get(which).ifPresent(e -> kept.put(at, e));
        }
        return DataResult.success(kept);
    }

    private synchronized Saved write(final Function<B, ResourceLocation> id) {
        final int[] at = places.keySet().toIntArray();
        Arrays.sort(at);
        final Map<Entry<B>, Integer> numbers = new LinkedHashMap<>();
        final int[] which = new int[at.length];
        for (int i = 0; i < at.length; i++) which[i] = numbers.computeIfAbsent(places.get(at[i]), e -> numbers.size());
        return new Saved(FORMAT, numbers.keySet().stream().map(e -> new SavedEntry(id.apply(e.block()), e.each())).toList(), at, which);
    }
}
