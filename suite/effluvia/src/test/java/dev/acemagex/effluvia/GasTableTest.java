package dev.acemagex.effluvia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.effluvia.world.GasTable;
import java.util.HashSet;
import java.util.Set;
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
