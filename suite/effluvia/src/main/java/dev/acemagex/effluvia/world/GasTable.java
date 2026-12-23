package dev.acemagex.effluvia.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

/**
 * What a chunk keeps about its gas cells beside the cloud blocks themselves: for each listed cell, the game time its next
 * update is due. It never changes once made, and it never hands out its arrays: C2ME writes a chunk's attachments on
 * another thread, from the object the chunk holds at that moment.
 *
 * <p>The blocks are the truth. A cell listed here that holds no cloud when the chunk loads is to be ignored.
 */
public final class GasTable {

    public static final int FORMAT = 1;
    public static final GasTable EMPTY = new GasTable(new int[0], new long[0]);
    private static final int Y_OFFSET = 2048;

    public static final Codec<GasTable> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
            Codec.INT.fieldOf("format").forGetter(Saved::format),
            Codec.INT_STREAM.fieldOf("cells").forGetter(s -> Arrays.stream(s.cells())),
            Codec.LONG_STREAM.fieldOf("due").forGetter(s -> Arrays.stream(s.due()))
    ).apply(i, Saved::read)).comapFlatMap(GasTable::load, t -> new Saved(FORMAT, t.cells, t.due));

    private record Saved(int format, int[] cells, long[] due) {
        static Saved read(final int format, final IntStream cells, final LongStream due) {
            return new Saved(format, cells.toArray(), due.toArray());
        }
    }

    private final int[] cells;
    private final long[] due;

    private GasTable(final int[] cells, final long[] due) {
        this.cells = cells;
        this.due = due;
    }

    /** A table of these cells, which must be in rising order with no cell twice. The arrays are copied. */
    public static GasTable of(final int[] cells, final long[] due) {
        return cells.length == 0 && due.length == 0 ? EMPTY : load(new Saved(FORMAT, cells.clone(), due.clone())).getOrThrow(IllegalArgumentException::new);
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
        return DataResult.success(new GasTable(s.cells, s.due));
    }

    /** A cell's number in its chunk. Only the low four bits of x and z count. */
    public static int cell(final int x, final int y, final int z) {
        return (y + Y_OFFSET) << 8 | (z & 15) << 4 | x & 15;
    }

    public boolean isEmpty() {
        return cells.length == 0;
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
        return o instanceof GasTable t && Arrays.equals(cells, t.cells) && Arrays.equals(due, t.due);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(cells) + Arrays.hashCode(due);
    }
}
