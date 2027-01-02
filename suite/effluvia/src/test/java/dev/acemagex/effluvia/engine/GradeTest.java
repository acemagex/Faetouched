package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.LongConsumer;
import org.junit.jupiter.api.Test;

/** Grades stay with their gas. Here a grade is a number, two become their mean by layers, and plain gas counts as 0. */
class GradeTest {

    private static final int SIZE = 7;
    private static final Grading MEAN = (a, layers, b, more) -> (value(a) * layers + value(b) * more) / (layers + more);

    private final Map<Long, Integer> cells = new HashMap<>();
    private final LongOpenHashSet walls = new LongOpenHashSet();
    /** How many writes go well until one is refused; -1 for no end. */
    private int writes = -1;
    private boolean puts = true;
    /** What a block beside the next write does when it is told of it. */
    private Runnable told;
    /** What the blocks beside every write do, but not beside those they cause themselves. */
    private LongConsumer meddler;

    private static double value(final Object grade) {
        return grade == null ? 0 : (Double) grade;
    }

    private static Gas gas(final String name, final boolean rising, final int density, final int settleAfter) {
        return new Gas(name, rising, density, 1, rising ? 0.33 : 0.2, Gas.NO_CEILING, Map.of(), settleAfter);
    }

    private GasLevel level(final Rules rules) {
        return new GasLevel(new Cells(), new Around(), rules, "a:world", 0, 100, false, MEAN);
    }

    private GasLevel level(final Reaction... reactions) {
        final List<GasFile> gases = List.of(file(gas("a:steam", true, -600, 0)), file(gas("a:smoke", true, -900, 0)), file(gas("a:dew", false, 600, 5)));
        return level(Rules.of(new Definitions(gases, List.of(reactions), List.of(), List.of(), List.of(), List.of(), List.of(), List.of())));
    }

    private static GasFile file(final Gas gas) {
        return new GasFile(gas.key(), "a:cloud", "a:fluid", gas, null, List.of());
    }

    // --- Moving ---

    /** Two gases that pass each other, in a room with walls in it: what each gas carries in all stays the same. */
    @Test
    void nothingIsWonOrLostOnTheWay() {
        final Random random = new Random(7);
        final GasLevel level = level();
        for (int i = 0; i < 40; i++) {
            walls.add(Pos.of(random.nextInt(SIZE), random.nextInt(SIZE), random.nextInt(SIZE)));
        }
        for (int i = 0; i < 120; i++) {
            level.add(random.nextInt(SIZE), random.nextInt(SIZE), random.nextInt(SIZE), random.nextInt(2), 1 + random.nextInt(8),
                    random.nextInt(3) == 0 ? null : (Object) (double) random.nextInt(100), 0);
        }
        final double[] before = carried(level);
        final Map<Long, Integer> start = new HashMap<>(cells);
        final GasEngine engine = new GasEngine(random::nextDouble);
        int updates = 0;
        for (int now = 1; now < 3000; now++) {
            updates += engine.tick(List.of(level), now);
        }
        assertTrue(updates > 1000 && !start.equals(cells), "the gas hardly moved: " + updates);
        final double[] after = carried(level);
        for (int g = 0; g < 2; g++) {
            assertTrue(before[g] > 1000);
            assertEquals(before[g], after[g], 1e-6, "gas " + g);
        }
        for (final long pos : level.gradesIn(0).keySet()) {
            assertTrue(cells.getOrDefault(pos, CellAccess.AIR) >= 0, "a grade without gas");
        }
    }

    /** A fan's move, of a whole cell and of a part, into air and into gas of another grade. */
    @Test
    void movedGasTakesItsGradeAlong() {
        final GasLevel level = level();
        level.add(1, 1, 1, 0, 6, 80.0, 0);
        level.add(4, 1, 1, 0, 2, 20.0, 0);
        assertEquals(2, level.move(Pos.of(1, 1, 1), Pos.of(4, 1, 1), 2, 0));
        assertEquals(50.0, level.gradeAt(4, 1, 1));
        assertEquals(80.0, level.gradeAt(1, 1, 1));
        assertEquals(4, level.move(Pos.of(1, 1, 1), Pos.of(1, 1, 5), 4, 0));
        assertEquals(80.0, level.gradeAt(1, 1, 5));
        assertNull(level.gradeAt(1, 1, 1), "a grade without gas");
    }

    /** The blocks beside each write put gas in, take it out and move it as a fan does, at once, in the cells of the move and round them: that is all that changes. */
    @Test
    void nothingIsWonOrLostWhileOthersPutInAndTakeOut() {
        othersPutInAndTakeOut();
    }

    /** Steam turns to smoke beside smoke, a layer at a time or a whole cell of it: both together stay as much, and carry as much. */
    @Test
    void aReactionWinsAndLosesNothingWhileOthersPutInAndTakeOut() {
        othersPutInAndTakeOut(steamToSmoke(1, new Reaction.MakeGas("a:smoke", 0, 0, true, false)));
        othersPutInAndTakeOut(steamToSmoke(1, new Reaction.MakeGas("a:smoke", 0, 0, true, true)));
        othersPutInAndTakeOut(steamToSmoke(Reaction.ALL, new Reaction.MakeGas("a:smoke", 0, 0, false, false)));
    }

    private static Reaction steamToSmoke(final int consume, final Reaction.Result made) {
        return new Reaction("a:rule", 1, "a:steam", List.of(new Reaction.OfGas("a:smoke")), List.of(), 1, 0.05, consume, 0, made, null, false, Reaction.SILENT, 0);
    }

    private void othersPutInAndTakeOut(final Reaction... reactions) {
        int meddled = 0;
        for (int seed = 0; seed < 15; seed++) {
            final Random random = new Random(seed);
            cells.clear();
            walls.clear();
            for (int i = 0; i < 60; i++) {
                walls.add(Pos.of(random.nextInt(SIZE), random.nextInt(SIZE), random.nextInt(SIZE)));
            }
            final GasLevel level = level(reactions);
            final double[] sum = new double[3];
            final int[] layers = new int[3];
            for (int i = 0; i < 100; i++) {
                put(level, random, Pos.of(random.nextInt(SIZE), random.nextInt(SIZE), random.nextInt(SIZE)), sum, layers);
            }
            final int[] times = {0};
            final int[] fanned = {0};
            meddler = pos -> {
                final long at = random.nextInt(3) == 0 ? pos : Pos.of(Pos.x(pos) + random.nextInt(3) - 1, Pos.y(pos) + random.nextInt(3) - 1, Pos.z(pos) + random.nextInt(3) - 1);
                if (random.nextInt(4) > 0) {
                    return;
                }
                times[0]++;
                final int what = random.nextInt(3);
                if (what == 0) {
                    put(level, random, at, sum, layers);
                } else if (what == 1) {
                    fanned[0] += level.move(at, anywhere(random), 1 + random.nextInt(8), 0);
                } else {
                    final int cell = cells.getOrDefault(at, CellAccess.AIR);
                    final double grade = value(level.gradeOf(at));
                    final int taken = level.take(Pos.x(at), Pos.y(at), Pos.z(at), 1 + random.nextInt(8), 0);
                    if (taken > 0) {
                        layers[CellAccess.gasOf(cell)] -= taken;
                        sum[CellAccess.gasOf(cell)] -= taken * grade;
                    }
                }
            };
            final GasEngine engine = new GasEngine(random::nextDouble);
            for (int now = 1; now < 250; now++) {
                engine.tick(List.of(level), now);
                level.move(anywhere(random), anywhere(random), 1 + random.nextInt(8), now);
            }
            meddler = null;
            assertTrue(fanned[0] > 0, "no gas was moved from within a move, seed " + seed);
            meddled += times[0];
            final double[] after = carried(level);
            final int[] left = new int[3];
            cells.values().stream().filter(c -> c >= 0).forEach(c -> left[CellAccess.gasOf(c)] += CellAccess.layersOf(c));
            assertEquals(layers[0] + layers[1], left[0] + left[1], "layers, seed " + seed);
            assertEquals(sum[0] + sum[1], after[0] + after[1], 1e-6, "what they carry, seed " + seed);
            if (reactions.length == 0) {
                assertEquals(layers[0], left[0], "layers of steam, seed " + seed);
                assertEquals(sum[0], after[0], 1e-6, "what steam carries, seed " + seed);
            } else {
                assertTrue(left[1] > layers[1], "no reaction ran, seed " + seed);
            }
            level.gradesIn(0).keySet().forEach(pos -> assertTrue(cells.getOrDefault(pos, CellAccess.AIR) >= 0, "a grade without gas"));
        }
        assertTrue(meddled > 2000, "too little was put in and taken out: " + meddled);
    }

    private static long anywhere(final Random random) {
        return Pos.of(random.nextInt(SIZE), random.nextInt(SIZE), random.nextInt(SIZE));
    }

    private static void put(final GasLevel level, final Random random, final long at, final double[] sum, final int[] layers) {
        final int gas = random.nextInt(2);
        final int n = 1 + random.nextInt(8);
        final double grade = random.nextInt(3) == 0 ? 0 : 1 + random.nextInt(99);
        final int in = n - level.add(Pos.x(at), Pos.y(at), Pos.z(at), gas, n, grade == 0 ? null : (Object) grade, 0);
        layers[gas] += in;
        sum[gas] += in * grade;
    }

    private double[] carried(final GasLevel level) {
        final double[] sum = new double[3];
        cells.forEach((pos, cell) -> {
            if (cell >= 0) {
                sum[CellAccess.gasOf(cell)] += CellAccess.layersOf(cell) * value(level.gradeOf(pos));
            }
        });
        return sum;
    }

    @Test
    void whatIsPutInMixesWithWhatIsThere() {
        final GasLevel level = level();
        level.add(1, 1, 1, 0, 2, 90.0, 0);
        assertEquals(90.0, level.gradeAt(1, 1, 1));
        level.add(1, 1, 1, 0, 4, null, 0);
        assertEquals(30.0, level.gradeAt(1, 1, 1));
        assertTrue(level.unsaved().contains(0L));
        level.take(1, 1, 1, 5, 0);
        assertEquals(30.0, level.gradeAt(1, 1, 1), "taking some changed the rest");
        level.take(1, 1, 1, 1, 0);
        level.add(1, 1, 1, 0, 1, 0);
        assertNull(level.gradeAt(1, 1, 1), "new gas has the grade of the old");
    }

    @Test
    void aRefusedWriteChangesNoGrade() {
        final GasLevel level = level();
        level.add(1, 1, 1, 0, 2, 90.0, 0);
        level.add(1, 2, 1, 1, 2, 10.0, 0);
        writes = 0;
        level.add(1, 1, 1, 0, 2, 10.0, 0);
        assertEquals(90.0, level.gradeAt(1, 1, 1));
        writes = 0;
        assertEquals(0, level.move(Pos.of(1, 1, 1), Pos.of(4, 1, 1), 2, 0));
        assertEquals(90.0, level.gradeAt(1, 1, 1));
        assertNull(level.gradeAt(4, 1, 1));
        assertEquals(CellAccess.gas(0, 2), cells.get(Pos.of(1, 1, 1)));
        writes = 1;
        assertTrue(!level.swap(Pos.of(1, 1, 1), cells.get(Pos.of(1, 1, 1)), Pos.of(1, 2, 1), cells.get(Pos.of(1, 2, 1))));
        assertEquals(90.0, level.gradeAt(1, 1, 1));
        assertEquals(10.0, level.gradeAt(1, 2, 1));
    }

    /** The one told of new gas finds it graded, and takes the grade along with the last of it. */
    @Test
    void gasIsGradedWhenItsNeighboursAreTold() {
        final GasLevel level = level();
        told = () -> {
            assertEquals(90.0, level.gradeAt(1, 1, 1));
            assertEquals(4, level.take(1, 1, 1, 4, 0));
        };
        level.add(1, 1, 1, 0, 4, 90.0, 0);
        assertNull(level.gradeAt(1, 1, 1), "a grade was left without its gas");
    }

    @Test
    void aCloudTakenAwayTakesItsGradeWithIt() {
        final GasLevel level = level();
        level.add(1, 1, 1, 0, 2, 90.0, 0);
        level.unsaved().clear();
        cells.remove(Pos.of(1, 1, 1));
        level.cloudGone(1, 1, 1);
        assertNull(level.gradeAt(1, 1, 1));
        assertEquals(1, level.unsaved().size(), "the chunk is not saved without it");
        level.unsaved().clear();
        level.cloudGone(1, 1, 1);
        assertEquals(0, level.unsaved().size(), "saved again for nothing");
    }

    @Test
    void gradesGoWithTheirChunkAndOutlastADataLoad() {
        final GasLevel level = level();
        level.add(1, 1, 1, 0, 2, 90.0, 0);
        final GasLevel after = new GasLevel(level, new Cells(), new Around(), level.rules);
        assertEquals(90.0, after.gradeAt(1, 1, 1));
        after.add(1, 1, 1, 0, 2, null, 0);
        assertEquals(45.0, after.gradeAt(1, 1, 1), "after the load it no longer knows how to mix");
        after.forgetChunk(0);
        assertNull(after.gradeAt(1, 1, 1));
    }

    // --- Settling and reacting ---

    @Test
    void settledGasHasNoGrade() {
        final GasLevel level = level();
        walls.add(Pos.of(1, 0, 1));
        for (final int[] side : new int[][] {{0, 1}, {2, 1}, {1, 0}, {1, 2}}) {
            walls.add(Pos.of(side[0], 1, side[1]));
        }
        level.add(1, 1, 1, 2, 8, 90.0, 0);
        run(level, 60);
        assertEquals(CellAccess.BLOCKED, cells.get(Pos.of(1, 1, 1)), "it did not settle");
        assertNull(level.gradeAt(1, 1, 1));
    }

    private static Reaction reaction(final Reaction.Result result, final int consume, final Reaction.Partner... with) {
        return new Reaction("a:rule", 1, "a:steam", List.of(with), List.of(), 1, 1, consume, 0, result, null, false, Reaction.SILENT, 0);
    }

    @Test
    void gasMadeByAReactionHasTheGradeOfWhatItWasMadeOf() {
        final GasLevel level = level(reaction(new Reaction.MakeGas("a:smoke", 0, 0, false, false), Reaction.ALL, new Reaction.OfBlock("a:fire", Map.of(), false)));
        level.add(1, 1, 1, 0, 4, 90.0, 0);
        run(level, 2);
        assertEquals(360, carried(level)[1], 1e-6, "4 layers of 90");
        assertEquals(0, carried(level)[0], 1e-6);
    }

    /** Steam in the middle and dew below it, shut in: 4 layers of steam and 2 of dew make 4 of smoke. */
    private double smoke(final Reaction.MakeGas made, final Object steam, final Object dew) {
        cells.clear();
        walls.clear();
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    if (x != 1 || y != 1 && y != 2 || z != 1) {
                        walls.add(Pos.of(x, y, z));
                    }
                }
            }
        }
        final GasLevel level = level(new Reaction("a:rule", 1, "a:steam", List.of(new Reaction.OfGas("a:dew")), List.of(), 1, 1, 4, 2, made, null, false, Reaction.SILENT, 0));
        level.add(1, 2, 1, 0, 4, steam, 0);
        level.add(1, 1, 1, 2, 8, dew, 0);
        run(level, 4);
        assertEquals(6, cells.values().stream().filter(c -> c >= 0 && CellAccess.gasOf(c) == 2).mapToInt(CellAccess::layersOf).sum(), "the dew did not lose 2 layers");
        return carried(level)[1];
    }

    @Test
    void twoGasesUsedUpMixInWhatTheyMake() {
        final Reaction.MakeGas here = new Reaction.MakeGas("a:smoke", 0, 0, false, false);
        assertEquals(4 * 70, smoke(here, 90.0, 30.0), 1e-6, "4 of 90 and 2 of 30");
        assertEquals(4 * 10, smoke(here, null, 30.0), 1e-6, "plain gas counts too");
        assertEquals(0, smoke(here, null, null), 1e-6);
    }

    @Test
    void aCellThatTurnsWholeKeepsItsGrade() {
        // The smoke belongs at the dew, which leaves it no room, so the steam itself turns.
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    if (x != 1 || y != 1 && y != 2 || z != 1) {
                        walls.add(Pos.of(x, y, z));
                    }
                }
            }
        }
        final GasLevel level = level(new Reaction("a:rule", 1, "a:steam", List.of(new Reaction.OfGas("a:dew")), List.of(), 1, 1, 1, 0,
                new Reaction.MakeGas("a:smoke", 0, 0, true, true), null, false, Reaction.SILENT, 0));
        level.add(1, 2, 1, 0, 4, 90.0, 0);
        level.add(1, 1, 1, 2, 8, 30.0, 0);
        run(level, 4);
        assertEquals(360, carried(level)[1], 1e-6);
    }

    @Test
    void gasGivenBackByARefusedReactionKeepsItsGrade() {
        final GasLevel level = level(reaction(new Reaction.PutBlock("a:ice", true), Reaction.ALL, new Reaction.OfBlock("a:fire", Map.of(), false)));
        for (int x = 0; x < SIZE; x++) {
            for (int y = 0; y < SIZE; y++) {
                for (int z = 0; z < SIZE; z++) {
                    if (x != 1 || y != 1 || z != 1) {
                        walls.add(Pos.of(x, y, z));
                    }
                }
            }
        }
        level.add(1, 1, 1, 0, 4, 90.0, 0);
        puts = false;
        run(level, 2);
        assertEquals(CellAccess.gas(0, 4), cells.get(Pos.of(1, 1, 1)));
        assertEquals(90.0, level.gradeAt(1, 1, 1));
        puts = true;
        level.wake(1, 1, 1, 3);
        run(level, 10);
        assertEquals(CellAccess.AIR, cells.get(Pos.of(1, 1, 1)));
        assertNull(level.gradeAt(1, 1, 1));
    }

    private static void run(final GasLevel level, final int ticks) {
        final GasEngine engine = new GasEngine(new Random(1)::nextDouble);
        for (int now = 1; now <= ticks; now++) {
            engine.tick(List.of(level), now);
        }
    }

    // --- The room ---

    private final class Cells implements CellAccess {
        @Override
        public int read(final int x, final int y, final int z) {
            final long pos = Pos.of(x, y, z);
            return x < 0 || y < 0 || z < 0 || x >= SIZE || y >= SIZE || z >= SIZE || walls.contains(pos) ? BLOCKED : cells.getOrDefault(pos, AIR);
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            if (writes == 0) {
                // One is refused, and the next goes well: what a swap takes back.
                writes = -1;
                return false;
            }
            writes = Math.max(-1, writes - 1);
            assertEquals(read(x, y, z), had, "written over what came there meanwhile");
            cells.put(Pos.of(x, y, z), cell);
            if (meddler != null) {
                final LongConsumer once = meddler;
                meddler = null;
                once.accept(Pos.of(x, y, z));
                meddler = once;
            }
            if (told != null) {
                final Runnable once = told;
                told = null;
                once.run();
            }
            return true;
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            cells.put(Pos.of(x, y, z), BLOCKED);
            return true;
        }
    }

    /** Every cell has a fire beside it. */
    private final class Around extends NoSurroundings {
        @Override
        public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
            return true;
        }

        @Override
        public boolean holds(final int x, final int y, final int z, final Condition condition) {
            return true;
        }

        @Override
        public boolean canPut(final int x, final int y, final int z, final Reaction.Result result) {
            return true;
        }

        @Override
        public boolean put(final int x, final int y, final int z, final Reaction.Result result) {
            return puts;
        }
    }
}
