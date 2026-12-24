package dev.acemagex.effluvia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.effluvia.engine.Pos;
import dev.acemagex.effluvia.world.GasTable;
import it.unimi.dsi.fastutil.longs.Long2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

class GasTableTest {

    private static final int[] CELLS = {GasTable.cell(3, -64, 5), GasTable.cell(4, -64, 5), GasTable.cell(0, 319, 15)};
    private static final long[] DUE = {7, 1L << 40, 0};

    @Test
    void comesBackFromItsSavedForm() {
        final GasTable table = GasTable.of(CELLS, DUE);
        final Tag tag = GasTable.CODEC.encodeStart(NbtOps.INSTANCE, table).getOrThrow();
        assertEquals(Tag.TAG_INT_ARRAY, ((CompoundTag) tag).get("cells").getId());
        assertEquals(Tag.TAG_LONG_ARRAY, ((CompoundTag) tag).get("due").getId());
        assertEquals(table, GasTable.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void doesNotChangeWithTheArraysItWasMadeFrom() {
        final int[] cells = CELLS.clone();
        final long[] due = DUE.clone();
        final GasTable table = GasTable.of(cells, due);
        cells[0] = 0;
        due[0] = 99;
        assertEquals(GasTable.of(CELLS, DUE), table);
    }

    @Test
    void findsACellAndSaysWhenThereIsNone() {
        final GasTable table = GasTable.of(CELLS, DUE);
        assertEquals(1L << 40, table.due(GasTable.cell(4, -64, 5), -1));
        assertEquals(-1, table.due(GasTable.cell(5, -64, 5), -1));
        assertSame(GasTable.EMPTY, GasTable.of(new int[0], new long[0]));
    }

    @Test
    void refusesWhatItCouldNotSearch() {
        assertThrows(IllegalArgumentException.class, () -> GasTable.of(new int[] {2, 1}, new long[2]));
        assertThrows(IllegalArgumentException.class, () -> GasTable.of(new int[] {1, 1}, new long[2]));
        assertThrows(IllegalArgumentException.class, () -> GasTable.of(new int[] {1}, new long[2]));
        final CompoundTag later = (CompoundTag) GasTable.CODEC.encodeStart(NbtOps.INSTANCE, GasTable.of(CELLS, DUE)).getOrThrow();
        later.putInt("format", 2);
        assertTrue(GasTable.CODEC.parse(NbtOps.INSTANCE, later).isError());
    }

    /** Or a chunk is saved again for nothing, or not saved when it must be. */
    @Test
    void isEqualOnlyWithTheSameCellsAndTimes() {
        final GasTable table = GasTable.of(new int[] {1, 2}, new long[] {5, 6});
        assertEquals(GasTable.of(new int[] {1, 2}, new long[] {5, 6}), table);
        assertEquals(GasTable.of(new int[] {1, 2}, new long[] {5, 6}).hashCode(), table.hashCode());
        assertNotEquals(GasTable.of(new int[] {1, 3}, new long[] {5, 6}), table);
        assertNotEquals(GasTable.of(new int[] {1, 2}, new long[] {5, 7}), table);
    }

    /** What the engine's queue holds for a chunk must come back the same, west and north of the origin too. */
    @Test
    void takesAChunksCellsAndHandsThemOut() {
        for (final int chunk : new int[] {-3, 0, 1_800_000}) {
            final Long2LongOpenHashMap waiting = new Long2LongOpenHashMap();
            for (int i = 0; i < 300; i++) {
                waiting.put(Pos.of(chunk * 16 + i * 7 % 16, -64 + i, (chunk + 1) * 16 + i * 5 % 16), 1000 - i);
            }
            final GasTable table = GasTable.of(waiting, it.unimi.dsi.fastutil.longs.Long2ObjectMaps.emptyMap());
            assertEquals(300, table.size());
            // The saved form refuses cells that are not in rising order.
            final GasTable again = GasTable.CODEC.parse(NbtOps.INSTANCE, GasTable.CODEC.encodeStart(NbtOps.INSTANCE, table).getOrThrow()).getOrThrow();
            final Long2LongOpenHashMap out = new Long2LongOpenHashMap();
            again.forEach(chunk, chunk + 1, out::put);
            assertEquals(waiting, out);
        }
        assertSame(GasTable.EMPTY, GasTable.of(new Long2LongOpenHashMap(), it.unimi.dsi.fastutil.longs.Long2ObjectMaps.emptyMap()));
    }

    /** The saved form is searched by halves, and a chunk is saved again only if its table differs: so the order is one. */
    @Test
    void putsCellsInOneOrderHoweverTheyCame() {
        final Random random = new Random(275);
        for (final int size : new int[] {1, 2, 64, 65, 700, 5000}) {
            final Long2LongLinkedOpenHashMap waiting = new Long2LongLinkedOpenHashMap();
            final TreeMap<Integer, Long> sorted = new TreeMap<>();
            while (waiting.size() < size) {
                // The lowest and the highest cell a place can name are among them.
                final int y = waiting.isEmpty() ? -2048 : waiting.size() == 1 ? 2047 : random.nextInt(-64, 320);
                final int x = waiting.isEmpty() ? 0 : waiting.size() == 1 ? 15 : random.nextInt(16);
                final int z = waiting.isEmpty() ? 0 : waiting.size() == 1 ? 15 : random.nextInt(16);
                final long due = random.nextInt(100);
                waiting.put(Pos.of(-32 + x, y, 48 + z), due);
                sorted.put(GasTable.cell(x, y, z), due);
            }
            final GasTable table = GasTable.of(waiting, it.unimi.dsi.fastutil.longs.Long2ObjectMaps.emptyMap());
            int i = 0;
            for (final Map.Entry<Integer, Long> e : sorted.entrySet()) {
                assertEquals(e.getKey(), table.cellAt(i));
                assertEquals(e.getValue(), table.dueAt(i++));
            }
            assertEquals(size, table.size());
        }
    }

    @Test
    void numbersEveryCellOfAColumnApart() {
        final Set<Integer> seen = new HashSet<>();
        for (int y = -2032; y < 2032; y++) {
            for (int i = 0; i < 256; i++) {
                assertTrue(seen.add(GasTable.cell(i & 15, y, i >> 4)));
            }
        }
        assertEquals(GasTable.cell(3, 0, 5), GasTable.cell(-13, 0, 21));
    }
}
