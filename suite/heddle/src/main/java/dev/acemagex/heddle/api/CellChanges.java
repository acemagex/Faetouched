package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;

/**
 * What one change did to a {@link CellGrid}: the grid's identity, the cells removed and the cells added, each in the
 * order they changed, taking the grid from version {@code from} to {@code to} (suite/heddle/docs/scenes-cell-bodies.md). A change
 * that did anything has {@code to == from + 1}; an empty one ({@link #none}) has {@code to == from} and is never worth
 * sending. At most {@link #MAX_CELLS} cells in both lists together, refused when made, read or written; the lists are
 * kept as unmodifiable copies.
 *
 * <p>Stored {@code { "grid", "from", "to", "removed"?: [...], "added"?: [...] }}; sent as the grid's identity, var-ints,
 * and each list as a count and the zig-zag var-int difference of each index from the one before it, so a chip's
 * neighbouring cells take a byte or two.
 *
 * <p>Since 0.13.0.
 */
public record CellChanges(long grid, int from, int to, IntList removed, IntList added) {

    /** Cells in one change at most: one held report's chips can reach 16 samples x 32 chips x 27 cells = 13,824. */
    public static final int MAX_CELLS = 16_384;

    public CellChanges {
        if (from < 0) throw new IllegalArgumentException("a change starts at version 0 or more, not " + from);
        removed = IntList.of(removed.toIntArray());
        added = IntList.of(added.toIntArray());
        final int n = removed.size() + added.size();
        if (n > MAX_CELLS) throw new IllegalArgumentException("a change holds at most " + MAX_CELLS + " cells, not " + n);
        if (n == 0 ? to != from : to != from + 1) {
            throw new IllegalArgumentException("a change of " + n + " cells goes from version " + from + " to " + (n == 0 ? from : from + 1) + ", not " + to);
        }
        for (int i = 0; i < n; i++) {
            final int c = i < removed.size() ? removed.getInt(i) : added.getInt(i - removed.size());
            if (c < 0 || c >= CellGrid.MAX_CELLS) throw new IllegalArgumentException("a changed cell's index is 0 to " + (CellGrid.MAX_CELLS - 1) + ", not " + c);
        }
    }

    /** A change that did nothing, to a grid at a version. */
    public static CellChanges none(final long grid, final int version) {
        return new CellChanges(grid, version, version, IntList.of(), IntList.of());
    }

    public boolean isEmpty() {
        return removed.isEmpty() && added.isEmpty();
    }

    private static final Codec<IntList> CELLS = Codec.INT.listOf().xmap(l -> {
        final IntArrayList out = new IntArrayList(l.size());
        for (final Integer i : l) out.add(i.intValue());
        return (IntList) out;
    }, l -> List.copyOf(l));

    public static final Codec<CellChanges> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("grid").forGetter(CellChanges::grid),
            Codec.INT.fieldOf("from").forGetter(CellChanges::from),
            Codec.INT.fieldOf("to").forGetter(CellChanges::to),
            CELLS.optionalFieldOf("removed", IntList.of()).forGetter(CellChanges::removed),
            CELLS.optionalFieldOf("added", IntList.of()).forGetter(CellChanges::added)).apply(i, CellChanges::new)));

    public static final StreamCodec<ByteBuf, CellChanges> STREAM_CODEC = StreamCodec.of((b, c) -> {
        b.writeLong(c.grid);
        VarInt.write(b, c.from);
        VarInt.write(b, c.to);
        writeCells(b, c.removed);
        writeCells(b, c.added);
    }, b -> {
        final long grid = b.readLong();
        final int from = VarInt.read(b);
        final int to = VarInt.read(b);
        final IntList removed = readCells(b, MAX_CELLS);
        final IntList added = readCells(b, MAX_CELLS - removed.size());
        return new CellChanges(grid, from, to, removed, added);
    });

    private static void writeCells(final ByteBuf b, final IntList cells) {
        VarInt.write(b, cells.size());
        int last = 0;
        for (int i = 0; i < cells.size(); i++) {
            final int d = cells.getInt(i) - last;
            VarInt.write(b, (d << 1) ^ (d >> 31));
            last = cells.getInt(i);
        }
    }

    /** Reads a list, refusing a count past what is left of the cap before allocating anything. */
    private static IntList readCells(final ByteBuf b, final int max) {
        final int n = VarInt.read(b);
        if (n < 0 || n > max) throw new IllegalArgumentException("a change holds at most " + MAX_CELLS + " cells");
        final IntArrayList out = new IntArrayList(n);
        int last = 0;
        for (int i = 0; i < n; i++) {
            final int z = VarInt.read(b);
            last += (z >>> 1) ^ -(z & 1);
            out.add(last);
        }
        return out;
    }
}
