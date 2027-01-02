package dev.acemagex.effluvia.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.acemagex.effluvia.data.Condition;
import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.GasFile;
import dev.acemagex.effluvia.data.Reaction;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;
import org.junit.jupiter.api.Test;

/** The collector's turn, a block's reading of gas, and the gas a look meets. */
class GearTest {

    private static final int STEAM = 0;
    private static final int MIASMA = 1;
    private static final List<String> ALL = List.of("up", "down", "north", "east", "south", "west");

    private final Map<Long, Integer> cells = new HashMap<>();
    /** Where ice lies, and where snow would fall. */
    private final Set<Long> ice = new HashSet<>();
    private final Set<Long> snowy = new HashSet<>();
    private boolean refuses;
    private final GasLevel level = new GasLevel(new Cells(), new Around(), Rules.none(List.of(
            new Gas("steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0), new Gas("miasma", false, 600, 1, 0, Gas.NO_CEILING, Map.of(), 0))),
            "a:world", 0, 100, false);

    // --- The collector ---

    @Test
    void aTurnTakesOneLayerFromEachCloudThatFits() {
        gas(0, 11, 0, STEAM, 3);
        gas(0, 9, 0, STEAM, 1);
        gas(1, 10, 0, MIASMA, 8);
        final Tank tank = new Tank(32);
        turn(tank, Collecting.ANY, List.of(), () -> 0);
        assertEquals(List.of(STEAM, STEAM), tank.held, "the first gas met decides");
        assertEquals(CellAccess.gas(STEAM, 2), read(0, 11, 0));
        assertEquals(CellAccess.AIR, read(0, 9, 0));
        assertEquals(CellAccess.gas(MIASMA, 8), read(1, 10, 0));
        assertEquals(6, level.dueAt(0, 11, 0, -1), "what is left was not woken");
    }

    @Test
    void theTankGetsTheGradeOfEachLayer() {
        gas(0, 11, 0, STEAM, 3);
        gas(0, 9, 0, STEAM, 1);
        level.restoreGrade(Pos.of(0, 9, 0), "fine");
        final Tank tank = new Tank(32);
        turn(tank, Collecting.ANY, List.of(), () -> 0);
        assertEquals(java.util.Arrays.asList(null, "fine"), tank.grades);
        assertNull(level.gradeAt(0, 9, 0), "the grade of a cell taken whole stayed behind");
    }

    @Test
    void aFilterPassesOverTheOtherGases() {
        gas(0, 11, 0, STEAM, 3);
        gas(1, 10, 0, MIASMA, 8);
        final Tank tank = new Tank(32);
        turn(tank, MIASMA, List.of(), () -> 0);
        assertEquals(List.of(MIASMA), tank.held);
        assertEquals(CellAccess.gas(STEAM, 3), read(0, 11, 0));
    }

    @Test
    void aFullTankLeavesTheGasWhereItIs() {
        gas(0, 11, 0, STEAM, 3);
        gas(0, 9, 0, STEAM, 3);
        ice.add(Pos.of(0, 10, -1));
        snowy.add(Pos.of(0, 10, -1));
        final Tank tank = new Tank(1);
        turn(tank, Collecting.ANY, List.of(source(STEAM, 1)), () -> 0);
        assertEquals(1, tank.held.size());
        assertEquals(5, CellAccess.layersOf(read(0, 11, 0)) + CellAccess.layersOf(read(0, 9, 0)));
    }

    @Test
    void whatTheWorldRefusesToGiveIsNotInTheTank() {
        gas(0, 11, 0, STEAM, 3);
        refuses = true;
        final Tank tank = new Tank(32);
        turn(tank, Collecting.ANY, List.of(), () -> 0);
        assertEquals(List.of(), tank.held);
    }

    @Test
    void iceGivesGasByChanceAndOnlyWhereItsConditionsHold() {
        final long north = Pos.of(0, 10, -1);
        ice.add(north);
        final List<Collecting.Source> rime = List.of(source(STEAM, 0.05));
        final Tank tank = new Tank(32);
        turn(tank, Collecting.ANY, rime, () -> 0.01);
        assertEquals(List.of(), tank.held, "no snow falls at the ice");
        // Snow at the collector itself does not count.
        snowy.add(Pos.of(0, 10, 0));
        turn(tank, Collecting.ANY, rime, () -> 0.01);
        assertEquals(List.of(), tank.held, "read at the collector, not at the ice");
        snowy.add(north);
        // It snows below as well, where no ice is.
        snowy.add(Pos.of(0, 9, 0));
        turn(tank, Collecting.ANY, rime, () -> 0.05);
        assertEquals(List.of(), tank.held, "the roll was lost");
        turn(tank, Collecting.ANY, rime, () -> 0.049);
        assertEquals(List.of(STEAM), tank.held);
        turn(tank, MIASMA, rime, () -> 0);
        assertEquals(List.of(STEAM), tank.held, "a filter for another gas let it in");
    }

    @Test
    void oneFaceGivesOneLayerAndEveryFaceItsOwn() {
        for (final long at : new long[] {Pos.of(0, 10, -1), Pos.of(0, 9, 0)}) {
            ice.add(at);
            snowy.add(at);
        }
        final Tank tank = new Tank(32);
        turn(tank, Collecting.ANY, List.of(source(STEAM, 1), source(STEAM, 1)), () -> 0);
        assertEquals(List.of(STEAM, STEAM), tank.held);
    }

    @Test
    void anIntakeGivesALayerInItsTimeOnAverage() {
        final GasFile steam = new GasFile("a:steam", "a:cloud", "a:fluid", new Gas("a:steam", true, -600, 1, 0, Gas.NO_CEILING, Map.of(), 0), null, List.of());
        final Definitions d = new Definitions(List.of(steam), List.of(), List.of(
                new Definitions.Intake("a:none", "a:missing", "a:ice", 10, List.of()),
                new Definitions.Intake("a:slow", "a:steam", "a:ice", 200, List.of(Condition.SNOWY, Condition.DAY)),
                new Definitions.Intake("a:fast", "a:steam", "a:ice", 4, List.of())), List.of(), List.of(), List.of(), List.of(), List.of());
        final List<Collecting.Source> sources = Collecting.sources(d);
        assertEquals(0.05, sources.get(0).chance());
        assertEquals(List.of(Condition.DAY, Condition.SNOWY), sources.get(0).when(), "the cheapest is not read first");
        assertEquals(1, sources.get(1).chance(), "more than a layer a turn");
    }

    /** A fan brings gas from a cell that the collector does not touch. */
    @Test
    void aFanFillsTheTankFromAfar() {
        gas(5, 10, 0, STEAM, 6);
        level.restoreGrade(Pos.of(5, 10, 0), "fine");
        final Tank tank = new Tank(5);
        assertEquals(0, draw(tank, MIASMA, 2), "a filter for another gas let it in");
        assertEquals(2, draw(tank, STEAM, 2));
        assertEquals(CellAccess.gas(STEAM, 4), read(5, 10, 0));
        assertEquals(3, draw(tank, Collecting.ANY, 8), "more went than fits");
        assertEquals(List.of("fine", "fine", "fine", "fine", "fine"), tank.grades);
        assertEquals(0, draw(tank, Collecting.ANY, 1));
        assertEquals(CellAccess.gas(STEAM, 1), read(5, 10, 0));
    }

    @Test
    void whatIsNotThereFillsNoTank() {
        final Tank tank = new Tank(32);
        assertEquals(0, draw(tank, Collecting.ANY, 8), "out of air");
        gas(5, 10, 0, STEAM, 2);
        refuses = true;
        assertEquals(0, draw(tank, Collecting.ANY, 8), "what the world refused");
        assertEquals(List.of(), tank.held);
        refuses = false;
        assertEquals(2, draw(tank, Collecting.ANY, Integer.MAX_VALUE), "more than there is");
        assertEquals(2, tank.asked, "the tank was asked about more than there is");
        assertEquals(2, tank.held.size());
    }

    private int draw(final Tank tank, final int only, final int layers) {
        return Collecting.draw(level, Pos.of(5, 10, 0), tank, only, layers, 5);
    }

    private void turn(final Tank tank, final int only, final List<Collecting.Source> sources, final DoubleSupplier random) {
        Collecting.turn(level, 0, 10, 0, tank, only, sources, random, 5);
    }

    private static Collecting.Source source(final int gas, final double chance) {
        return new Collecting.Source(gas, new Reaction.OfBlock("a:ice", Map.of(), false), chance, List.of(Condition.SNOWY));
    }

    // --- Sensors ---

    @Test
    void aReadingCountsTheFacesWithEnoughOfItsGases() {
        gas(0, 11, 0, STEAM, 3);
        gas(0, 9, 0, STEAM, 4);
        gas(1, 10, 0, MIASMA, 8);
        assertEquals(new Reading(true, 1, 4, 0), read(ask(ALL, 4, 1, 0, STEAM)));
        assertEquals(new Reading(false, 1, 4, 0), read(ask(ALL, 4, 2, 0, STEAM)));
        assertEquals(new Reading(true, 2, 7, 0), read(ask(ALL, 1, 2, 0, STEAM)));
        assertEquals(new Reading(true, 3, 15, 0), read(ask(ALL, 1, 3, 0, STEAM, MIASMA)));
        assertEquals(new Reading(true, 1, 8, 0), read(ask(List.of("east"), 1, 1, 0, STEAM, MIASMA)));
        assertEquals(new Reading(false, 0, 0, 0), read(ask(List.of("west"), 1, 1, 0, STEAM, MIASMA)));
        assertEquals(CellAccess.gas(STEAM, 3), read(0, 11, 0), "reading took gas");
    }

    @Test
    void aReadingSpendsTheFullestCellFirst() {
        gas(0, 11, 0, STEAM, 3);
        gas(0, 9, 0, STEAM, 5);
        assertEquals(new Reading(false, 2, 8, 0), read(ask(ALL, 1, 1, 9, STEAM)));
        assertEquals(CellAccess.gas(STEAM, 5), read(0, 9, 0), "a reading short of gas took some");
        assertEquals(new Reading(true, 2, 8, 6), read(ask(ALL, 1, 1, 6, STEAM)));
        assertEquals(CellAccess.AIR, read(0, 9, 0));
        assertEquals(CellAccess.gas(STEAM, 2), read(0, 11, 0));
    }

    @Test
    void aReadingWhoseGasCannotBeTakenIsNotMet() {
        gas(0, 11, 0, STEAM, 3);
        refuses = true;
        assertEquals(new Reading(false, 1, 3, 0), read(ask(ALL, 1, 1, 1, STEAM)));
    }

    private Reading read(final Reading.Ask ask) {
        return Reading.take(level, 0, 10, 0, ask, 5);
    }

    private static Reading.Ask ask(final List<String> faces, final int minLayers, final int minFaces, final int spend, final int... gases) {
        return new Reading.Ask(IntSet.of(gases), faces, minLayers, minFaces, spend);
    }

    // --- Looking ---

    @Test
    void aLookMeetsTheFirstGas() {
        gas(3, 10, 0, STEAM, 2);
        gas(4, 10, 0, STEAM, 8);
        assertEquals(new Sight(3, 10, 0, CellAccess.gas(STEAM, 2)), look(1, 0, 0, 4.5));
        assertNull(look(1, 0, 0, 2.4), "it is 2.5 blocks away");
        assertNull(look(10, 0, 0, 2.4), "a longer arrow reaches no farther");
        assertNull(look(-1, 0, 0, 4.5));
        assertNull(look(0, 0, 0, 4.5), "a look with no direction");
    }

    @Test
    void aLookBackIsMeasuredFromTheEye() {
        gas(-2, 10, 0, STEAM, 2);
        final double[] eye = {0.2, 10.5, 0.5};
        assertEquals(-2, Sight.along(level::cellAt, eye, new double[] {-1, 0, 0}, 1.3).x(), "it is 1.2 blocks away");
        assertNull(Sight.along(level::cellAt, eye, new double[] {-1, 0, 0}, 1.1));
    }

    @Test
    void aLookPassesFencesAndEndsAtAWall() {
        gas(3, 10, 0, STEAM, 2);
        cells.put(Pos.of(2, 10, 0), CellAccess.PERMEABLE);
        assertEquals(3, look(1, 0, 0, 4.5).x());
        cells.put(Pos.of(1, 10, 0), CellAccess.BLOCKED);
        assertNull(look(1, 0, 0, 4.5));
    }

    @Test
    void aSlantedLookGoesThroughEveryCellOnItsWay() {
        // From the middle of a cell at 2 across for 1 down: (1, 10), (1, 9), (2, 9), and back the other way.
        gas(1, 9, 0, STEAM, 1);
        assertEquals(new Sight(1, 9, 0, CellAccess.gas(STEAM, 1)), look(2, -1.1, 0, 4.5));
        gas(0, 10, -1, MIASMA, 1);
        gas(-1, 10, -1, STEAM, 1);
        assertEquals(new Sight(0, 10, -1, CellAccess.gas(MIASMA, 1)), look(-1, 0, -1.1, 4.5));
    }

    private Sight look(final double x, final double y, final double z, final double range) {
        return Sight.along(level::cellAt, new double[] {0.5, 10.5, 0.5}, new double[] {x, y, z}, range);
    }

    // --- The world ---

    private void gas(final int x, final int y, final int z, final int gas, final int layers) {
        cells.put(Pos.of(x, y, z), CellAccess.gas(gas, layers));
    }

    private int read(final int x, final int y, final int z) {
        return cells.getOrDefault(Pos.of(x, y, z), CellAccess.AIR);
    }

    private static final class Tank implements Collecting.Tank {
        private final List<Integer> held = new ArrayList<>();
        private final List<Object> grades = new ArrayList<>();
        private final int most;
        private int asked;

        Tank(final int most) {
            this.most = most;
        }

        @Override
        public int room(final int gas, final Object grade, final int layers) {
            asked = layers;
            return held.isEmpty() || held.getFirst() == gas ? Math.min(layers, most - held.size()) : 0;
        }

        @Override
        public void add(final int gas, final Object grade, final int layers) {
            for (int i = 0; i < layers; i++) {
                held.add(gas);
                grades.add(grade);
            }
        }
    }

    private final class Cells implements CellAccess {
        @Override
        public int read(final int x, final int y, final int z) {
            return GearTest.this.read(x, y, z);
        }

        @Override
        public boolean write(final int x, final int y, final int z, final int cell, final int had) {
            if (!refuses) {
                cells.put(Pos.of(x, y, z), cell);
            }
            return !refuses;
        }

        @Override
        public boolean settle(final int x, final int y, final int z, final int gas) {
            return false;
        }
    }

    private final class Around extends NoSurroundings {
        @Override
        public boolean matches(final int x, final int y, final int z, final Reaction.Partner partner) {
            return ice.contains(Pos.of(x, y, z));
        }

        @Override
        public boolean holds(final int x, final int y, final int z, final Condition condition) {
            return condition == Condition.SNOWY && snowy.contains(Pos.of(x, y, z));
        }
    }
}
