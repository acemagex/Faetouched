package dev.acemagex.effluvia.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.effluvia.engine.Pos;
import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2LongMaps;
import java.util.Arrays;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/**
 * What a chunk keeps about its gas cells beside the cloud blocks themselves: for each cell that waits, the game time its
 * next update is due, and the grades of those whose gas is not plain. It never changes once made, and it never hands out its arrays: C2ME writes a chunk's attachments on
 * another thread, from the object the chunk holds at that moment.
 *
 * <p>The blocks are the truth. A cell listed here that holds no cloud when the chunk loads is to be ignored.
 */
public final class GasTable {

    public static final int FORMAT = 1;
    public static final GasTable EMPTY = new GasTable(new int[0], new long[0], GradeTable.EMPTY);
    private static final int Y_OFFSET = 2048;

    public static final Codec<GasTable> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
            Codec.INT.fieldOf("format").forGetter(Saved::format),
            Codec.INT_STREAM.fieldOf("cells").forGetter(s -> Arrays.stream(s.cells())),
            Codec.LONG_STREAM.fieldOf("due").forGetter(s -> Arrays.stream(s.due())),
            GradeTable.CODEC.optionalFieldOf("grades", GradeTable.EMPTY).forGetter(Saved::grades)
    ).apply(i, Saved::read)).comapFlatMap(GasTable::load, t -> new Saved(FORMAT, t.cells, t.due, t.grades));

    private record Saved(int format, int[] cells, long[] due, GradeTable grades) {
        static Saved read(final int format, final IntStream cells, final LongStream due, final GradeTable grades) {
            return new Saved(format, cells.toArray(), due.toArray(), grades);
        }
    }

    private final int[] cells;
    private final long[] due;
    private final GradeTable grades;

    private GasTable(final int[] cells, final long[] due, final GradeTable grades) {
        this.cells = cells;
        this.due = due;
        this.grades = grades;
    }

    /** A table of these cells, which must be in rising order with no cell twice. The arrays are copied. */
    public static GasTable of(final int[] cells, final long[] due) {
        return cells.length == 0 && due.length == 0 ? EMPTY : load(new Saved(FORMAT, cells.clone(), due.clone(), GradeTable.EMPTY)).getOrThrow(IllegalArgumentException::new);
    }

    /**
     * One chunk's cells, as the engine numbers them.
     *
     * @param waiting those that wait for an update, and when each is due
     * @param graded  those whose gas has a grade, and which
     */
    public static GasTable of(final Long2LongMap waiting, final Long2ObjectMap<Object> graded) {
        final int[] found = new int[waiting.size()];
        final long[] when = new long[found.length];
        int n = 0;
        for (final Long2LongMap.Entry e : Long2LongMaps.fastIterable(waiting)) {
            found[n] = cell(e.getLongKey());
            when[n++] = e.getLongValue();
        }
        final int[] rank = ranks(found);
        final int[] cells = new int[n];
        final long[] due = new long[n];
        for (int i = 0; i < n; i++) {
            cells[rank[i]] = found[i];
            due[rank[i]] = when[i];
        }
        return n == 0 && graded.isEmpty() ? EMPTY : new GasTable(cells, due, GradeTable.of(graded));
    }

    /**
     * For each of these cells, how many of them have a lower number: where it goes in rising order. No cell may be there
     * twice. They are counted, not compared: a table is made for every chunk whose gas moved, every tick, and sorting its
     * cells took most of that time.
     */
    static int[] ranks(final int[] cells) {
        int low = Integer.MAX_VALUE;
        int high = 0;
        for (final int cell : cells) {
            low = Math.min(low, cell);
            high = Math.max(high, cell);
        }
        final int first = low >> 6;
        final long[] there = new long[cells.length == 0 ? 0 : (high >> 6) - first + 1];
        for (final int cell : cells) {
            there[(cell >> 6) - first] |= 1L << cell;
        }
        final int[] before = new int[there.length];
        for (int i = 1; i < there.length; i++) {
            before[i] = before[i - 1] + Long.bitCount(there[i - 1]);
        }
        final int[] rank = new int[cells.length];
        for (int i = 0; i < cells.length; i++) {
            final int word = (cells[i] >> 6) - first;
            rank[i] = before[word] + Long.bitCount(there[word] & (1L << cells[i]) - 1);
        }
        return rank;
    }

    static int cell(final long pos) {
        return cell(Pos.x(pos), Pos.y(pos), Pos.z(pos));
    }

    /** Where a cell of this number is in a chunk, as the engine numbers cells. */
    static long place(final int cell, final int chunkX, final int chunkZ) {
        return Pos.of(chunkX << 4 | cell & 15, (cell >> 8) - Y_OFFSET, chunkZ << 4 | cell >> 4 & 15);
    }

    GradeTable grades() {
        return grades;
    }

    /** Hands out each cell that waits, as the engine numbers cells, with its due time. */
    public void forEach(final int chunkX, final int chunkZ, final LongBinaryConsumer to) {
        for (int i = 0; i < cells.length; i++) {
            to.accept(place(cells[i], chunkX, chunkZ), due[i]);
        }
    }

    @FunctionalInterface
    public interface LongBinaryConsumer {
        void accept(long pos, long due);
    }

    private static DataResult<GasTable> load(final Saved s) {
        if (s.format != FORMAT) {
            return DataResult.error(() -> "unknown gas table format " + s.format);
        }
        if (s.cells.length != s.due.length) {
            return DataResult.error(() -> s.cells.length + " cells but " + s.due.length + " due times");
        }
        for (int i = 1; i < s.cells.length; i++) {
            if (s.cells[i - 1] >= s.cells[i]) {
                return DataResult.error(() -> "the cells are not in rising order");
            }
        }
        return DataResult.success(new GasTable(s.cells, s.due, s.grades));
    }

    /** A cell's number in its chunk. Only the low four bits of x and z count. */
    public static int cell(final int x, final int y, final int z) {
        return (y + Y_OFFSET) << 8 | (z & 15) << 4 | x & 15;
    }

    public boolean isEmpty() {
        return cells.length == 0 && grades.isEmpty();
    }

    public int size() {
        return cells.length;
    }

    public int cellAt(final int index) {
        return cells[index];
    }

    public long dueAt(final int index) {
        return due[index];
    }

    /** The due time of a cell, or {@code otherwise} if it is not listed. */
    public long due(final int cell, final long otherwise) {
        final int i = Arrays.binarySearch(cells, cell);
        return i < 0 ? otherwise : due[i];
    }

    @Override
    public boolean equals(final Object o) {
        return o instanceof GasTable t && Arrays.equals(cells, t.cells) && Arrays.equals(due, t.due) && grades.equals(t.grades);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Arrays.hashCode(cells) + Arrays.hashCode(due)) + grades.hashCode();
    }
}
