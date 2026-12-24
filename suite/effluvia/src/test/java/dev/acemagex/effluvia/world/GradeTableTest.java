package dev.acemagex.effluvia.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import dev.acemagex.effluvia.engine.Pos;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The grades of a chunk's gas, saved in its table. Here a grade is a word. */
class GradeTableTest {

    private static final int CHUNK = -3;
    private static final Consumer<String> TOLD = GradeTable.unread;

    /** The saved form is asked for once in a game, so every test of this class has the same. */
    private static final class Words implements StackGrading {
        @Override
        public Object merge(final Object there, final int layers, final Object comes, final int more) {
            return there;
        }

        @Override
        public Codec<Object> codec() {
            return Codec.STRING.xmap(s -> s, o -> (String) o);
        }

        @Override
        public Map<DataComponentType<?>, Tag> intoTank(final Object grade, final FluidStack stack) {
            return Map.of();
        }

        @Override
        public Object fromStack(final FluidStack stack) {
            return null;
        }
    }

    @BeforeEach
    void words() {
        Gradings.use(new Words());
    }

    @AfterEach
    void nobody() {
        GradeTable.unread = TOLD;
        Gradings.use(StackGrading.UNKNOWN);
    }

    private static Long2ObjectOpenHashMap<Object> graded() {
        final Long2ObjectOpenHashMap<Object> cells = new Long2ObjectOpenHashMap<>();
        final String[] words = {"fine", "coarse", "fair"};
        for (int i = 0; i < 300; i++) {
            cells.put(place(i), words[i % 3]);
        }
        return cells;
    }

    private static long place(final int i) {
        return Pos.of(CHUNK * 16 + i * 7 % 16, -64 + i, 16 + i * 5 % 16);
    }

    private static GasTable table(final Long2ObjectOpenHashMap<Object> graded) {
        return GasTable.of(new Long2LongOpenHashMap(), graded);
    }

    private static CompoundTag save(final GasTable table) {
        return (CompoundTag) GasTable.CODEC.encodeStart(NbtOps.INSTANCE, table).getOrThrow();
    }

    @Test
    void comesBackAsItWasSaved() {
        final GasTable table = table(graded());
        assertFalse(table.isEmpty(), "gas at rest is not saved");
        assertEquals(0, table.size());
        final CompoundTag saved = save(table);
        assertEquals(3, saved.getCompound("grades").getList("list", Tag.TAG_STRING).size(), "a grade is written once for all its cells");
        final Long2ObjectOpenHashMap<Object> back = new Long2ObjectOpenHashMap<>();
        GasTable.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().grades().forEach(CHUNK, 1, back::put);
        assertEquals(graded(), back);
    }

    @Test
    void aTableWithNoneSaysNothingOfThem() {
        final Long2LongOpenHashMap waiting = new Long2LongOpenHashMap();
        waiting.put(Pos.of(1, 2, 3), 4);
        final CompoundTag saved = save(GasTable.of(waiting, new Long2ObjectOpenHashMap<>()));
        assertFalse(saved.contains("grades"));
        assertSame(GradeTable.EMPTY, GasTable.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().grades());
    }

    /** Or a chunk at rest is saved again and again. */
    @Test
    void isTheSameHoweverTheGradesCame() {
        // The order of a hash map's cells depends on its size.
        final Long2ObjectOpenHashMap<Object> wide = new Long2ObjectOpenHashMap<>(20_000);
        wide.putAll(graded());
        assertNotEquals(List.copyOf(graded().keySet()), List.copyOf(wide.keySet()), "both came in one order, so this shows nothing");
        assertEquals(table(graded()), table(wide));
    }

    /** Or a chunk is not saved when it must be. */
    @Test
    void isEqualOnlyWithTheSameGrades() {
        final GasTable table = table(graded());
        assertEquals(table(graded()), table);
        assertEquals(table(graded()).hashCode(), table.hashCode());
        final Long2ObjectOpenHashMap<Object> other = graded();
        other.put(Pos.of(CHUNK * 16, -64, 16), "coarse");
        assertNotEquals(table(other), table);
        final Long2ObjectOpenHashMap<Object> renamed = graded();
        renamed.replaceAll((pos, grade) -> grade.equals("fine") ? "finer" : grade);
        assertNotEquals(table(renamed), table);
        final Long2ObjectOpenHashMap<Object> moved = graded();
        moved.put(Pos.of(CHUNK * 16, 300, 16), moved.remove(Pos.of(CHUNK * 16, -64, 16)));
        assertNotEquals(table(moved), table);
        // Neither of these changes the list, which is in the order the grades come up.
        final Long2ObjectOpenHashMap<Object> swapped = graded();
        swapped.put(place(3), "coarse");
        assertNotEquals(table(swapped), table);
        final Long2ObjectOpenHashMap<Object> higher = graded();
        higher.put(Pos.of(CHUNK * 16, 300, 16), higher.remove(place(299)));
        assertNotEquals(table(higher), table);
    }

    /** The cells that wait are worth more than the grades. */
    @Test
    void gradesThatCannotBeReadAreLeftOut() {
        final Long2LongOpenHashMap waiting = new Long2LongOpenHashMap();
        waiting.put(Pos.of(CHUNK * 16, 2, 16), 4);
        final List<String> told = new ArrayList<>();
        GradeTable.unread = told::add;
        for (int i = 0; i < 3; i++) {
            final CompoundTag saved = save(GasTable.of(waiting, graded()));
            final CompoundTag grades = saved.getCompound("grades");
            final int[] which = grades.getIntArray("which");
            switch (i) {
                case 0 -> which[5] = 3;
                case 1 -> which[5] = -1;
                default -> grades.putIntArray("which", new int[299]);
            }
            final GasTable read = GasTable.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            assertEquals(1, read.size());
            assertTrue(read.grades().isEmpty(), "case " + i);
            assertEquals(i + 1, told.size(), "nobody was told: " + told);
        }
    }
}
