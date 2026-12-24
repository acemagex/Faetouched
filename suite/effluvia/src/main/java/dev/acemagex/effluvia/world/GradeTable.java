package dev.acemagex.effluvia.world;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.slf4j.Logger;

/**
 * The grades of a chunk's gas, for its {@link GasTable}: each graded cell, at rest or not, and which grade of a list it has.
 * It never changes once made, as the table does not. A cell listed here that holds no cloud when the chunk loads is to be
 * ignored.
 */
final class GradeTable {

    private static final Logger LOG = LogUtils.getLogger();

    static final GradeTable EMPTY = new GradeTable(new int[0], new int[0], List.of());

    private record Saved(IntStream cells, IntStream which, List<Object> list) {
    }

    /** Where a list that could not be read is told of. */
    static Consumer<String> unread = why -> LOG.error("Effluvia: a chunk's gas lost its values: {}", why);

    private static final Codec<GradeTable> STRICT = RecordCodecBuilder.<Saved>create(i -> i.group(
            Codec.INT_STREAM.fieldOf("cells").forGetter(Saved::cells),
            Codec.INT_STREAM.fieldOf("which").forGetter(Saved::which),
            Codec.lazyInitialized(() -> Gradings.current().codec()).listOf().fieldOf("list").forGetter(Saved::list)
    ).apply(i, Saved::new)).comapFlatMap(GradeTable::load, t -> new Saved(Arrays.stream(t.cells), Arrays.stream(t.which), t.list));

    /** A list that cannot be read is told of and left out: the cells that wait are in the same table, and must not go with it. */
    static final Codec<GradeTable> CODEC = Codec.of(STRICT, new Decoder<>() {
        @Override
        public <T> DataResult<Pair<GradeTable, T>> decode(final DynamicOps<T> ops, final T input) {
            final DataResult<Pair<GradeTable, T>> read = STRICT.decode(ops, input);
            // Asked for here: Codec.orElse gives a message that nobody reads to no one.
            read.ifError(e -> unread.accept(e.message()));
            return read.isError() ? DataResult.success(Pair.of(EMPTY, input)) : read;
        }
    });

    private final int[] cells;
    private final int[] which;
    private final List<Object> list;

    private GradeTable(final int[] cells, final int[] which, final List<Object> list) {
        this.cells = cells;
        this.which = which;
        this.list = list;
    }

    private static DataResult<GradeTable> load(final Saved s) {
        final int[] cells = s.cells.toArray();
        final int[] which = s.which.toArray();
        return cells.length != which.length ? DataResult.error(() -> cells.length + " cells but " + which.length + " grades")
                : Arrays.stream(which).anyMatch(w -> w < 0 || w >= s.list.size()) ? DataResult.error(() -> "a cell's grade is not in the list of " + s.list.size())
                : DataResult.success(new GradeTable(cells, which, List.copyOf(s.list)));
    }

    /** The graded cells of one chunk, as the engine numbers them. Equal grades are one object, so the list is told apart by identity. */
    static GradeTable of(final Long2ObjectMap<Object> graded) {
        if (graded.isEmpty()) {
            return EMPTY;
        }
        final int[] found = new int[graded.size()];
        final Object[] has = new Object[found.length];
        int n = 0;
        for (final Long2ObjectMap.Entry<Object> e : Long2ObjectMaps.fastIterable(graded)) {
            found[n] = GasTable.cell(e.getLongKey());
            has[n++] = e.getValue();
        }
        final int[] rank = GasTable.ranks(found);
        final int[] cells = new int[n];
        final Object[] grades = new Object[n];
        for (int i = 0; i < n; i++) {
            cells[rank[i]] = found[i];
            grades[rank[i]] = has[i];
        }
        final int[] which = new int[n];
        final Reference2IntLinkedOpenHashMap<Object> list = new Reference2IntLinkedOpenHashMap<>();
        for (int i = 0; i < n; i++) {
            final Object grade = grades[i];
            list.putIfAbsent(grade, list.size());
            which[i] = list.getInt(grade);
        }
        return new GradeTable(cells, which, List.copyOf(list.keySet()));
    }

    @FunctionalInterface
    interface Each {
        void accept(long pos, Object grade);
    }

    void forEach(final int chunkX, final int chunkZ, final Each to) {
        for (int i = 0; i < cells.length; i++) {
            to.accept(GasTable.place(cells[i], chunkX, chunkZ), list.get(which[i]));
        }
    }

    boolean isEmpty() {
        return cells.length == 0;
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof GradeTable t && Arrays.equals(cells, t.cells) && Arrays.equals(which, t.which) && list.equals(t.list);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Arrays.hashCode(cells) + Arrays.hashCode(which)) + list.hashCode();
    }
}
