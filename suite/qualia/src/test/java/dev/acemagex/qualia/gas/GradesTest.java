package dev.acemagex.qualia.gas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergePortion;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.GasGrade;
import dev.acemagex.qualia.api.GasGrades;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.quale.Definitions;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import dev.acemagex.qualia.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

/** Grades of gas: how they join, that equal ones are one object, and that nothing is lost in a cloud or a tank. */
class GradesTest {

    private static final Quale PURITY = quale("p:purity", "percentage", "\"gas\",\"fluid\"", "\"weighted\"", 0);
    private static final Quale HEAT = quale("p:heat", "percentage", "\"gas\"", "\"weighted\"", 10);
    private static final Quale TAINT = quale("p:taint", "percentage", "\"gas\"", "{\"rule\":\"highest\",\"min_share\":10}", 0);
    private static final Quale VISCOSITY = quale("p:viscosity", "percentage", "\"fluid\"", "\"weighted\"", 0);
    private static final Predicate<Quale> TANK = q -> q.carries(Carrier.GAS) && q.carries(Carrier.FLUID);

    private final Definitions definitions = new Definitions(TestQualia.reader(), Optional::empty);
    private final Grades gas = new Grades(definitions, null);

    GradesTest() {
        definitions.setServer(new QualeSet(List.of(PURITY, HEAT, TAINT, VISCOSITY)), Map.of());
    }

    private static Quale quale(final String id, final String shape, final String carriers, final String combine, final int normal) {
        return TestQualia.quale(id, "{\"format\":1,\"shape\":\"" + shape + "\",\"default\":" + normal + ",\"carriers\":[" + carriers + "],\"combine\":" + combine + ",\"colour\":\"red\"}");
    }

    private GasGrade grade(final Quale quale, final int value) {
        return gas.with(null, quale.id(), new JsonPrimitive(value)).getOrThrow().orElse(null);
    }

    private int shown(final GasGrade grade, final Quale quale) {
        return gas.value(grade, quale.id()).orElseThrow().value();
    }

    @Test
    void equalGradesAreOneObject() {
        final GasGrade a = grade(PURITY, 90), b = grade(PURITY, 40);
        assertSame(a, grade(PURITY, 90));
        assertNotSame(a, b);
        assertSame(gas.merge(a, 1, b, 3), gas.merge(b, 6, a, 2));
        assertSame(a, gas.merge(a, 5, a, 1));
        final List<GasGrade> many = IntStream.range(0, 4000).parallel().mapToObj(i -> gas.merge(a, 1, b, 1 + i % 8)).toList();
        for (int i = 8; i < many.size(); i++) assertSame(many.get(i % 8), many.get(i), "made on any thread");
    }

    @Test
    void plainGasIsNull() {
        assertNull(gas.merge(null, 3, null, 2));
        assertNull(grade(HEAT, 10), "a value at its default");
        assertEquals(Optional.empty(), gas.with(grade(HEAT, 70), HEAT.id(), new JsonPrimitive(10)).getOrThrow());
        assertEquals(10, shown(null, HEAT));
        assertNull(gas.merge(grade(HEAT, 20), 1, grade(HEAT, 0), 1), "a mean that is the default");
    }

    @Test
    void aMeanGoesByAmountAndKeepsItsFraction() {
        final GasGrade mixed = gas.merge(grade(PURITY, 40), 7, grade(PURITY, 90), 1);
        assertEquals(46, shown(mixed, PURITY), "46.25");
        assertEquals(47, shown(gas.merge(mixed, 8, grade(PURITY, 50), 2), PURITY), "46.25 and 50 are 47: from 46 it would be 46.8");
        assertEquals(20, shown(gas.merge(null, 3, grade(HEAT, 50), 1), HEAT), "plain gas counts as the default, 10");
        assertEquals(20, shown(gas.merge(grade(HEAT, 50), 1, null, 3), HEAT), "on either side");
    }

    @Test
    void theOtherShapesMixToo() {
        final Quale cold = TestQualia.quale("p:cold", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":-50,\"max\":50},\"default\":0,\"carriers\":[\"gas\",\"fluid\"],\"combine\":\"weighted\"}");
        final Quale marks = TestQualia.quale("p:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"salt\",\"soot\"]},\"carriers\":[\"gas\"],\"combine\":{\"rule\":\"union\",\"min_share\":10}}");
        final Quale cut = TestQualia.quale("p:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"gas\"],\"combine\":\"weighted\"}");
        definitions.setServer(new QualeSet(List.of(cold, marks, cut)), Map.of());
        final GasGrade cool = gas.merge(grade(cold, -20), 3, grade(cold, 10), 1);
        assertEquals(-13, shown(cool, cold), "-12.5 is rounded down");
        final Values.Merge.Joined held = gas.held(cool, TANK);
        assertSame(cool, gas.from(held.values(), held.remainder()));
        assertNull(gas.merge(grade(cold, -20), 1, grade(cold, 10), 2));
        final GasGrade salt = gas.with(null, marks.id(), JsonParser.parseString("[\"salt\"]")).getOrThrow().orElseThrow(), soot = gas.with(null, marks.id(), JsonParser.parseString("[\"soot\"]")).getOrThrow().orElseThrow();
        assertSame(gas.with(null, marks.id(), JsonParser.parseString("[\"salt\",\"soot\"]")).getOrThrow().orElseThrow(), gas.merge(salt, 7, soot, 1));
        final GasGrade clean = gas.with(null, cut.id(), new JsonPrimitive("clean")).getOrThrow().orElseThrow();
        assertSame(gas.with(null, cut.id(), new JsonPrimitive("fair")).getOrThrow().orElseThrow(), gas.merge(clean, 2, null, 2));
    }

    @Test
    void nothingJoinedChangesNothing() {
        final GasGrade a = grade(PURITY, 90), b = grade(PURITY, 40);
        assertSame(a, gas.merge(a, 4, b, 0));
        assertSame(b, gas.merge(a, 0, b, 4));
        assertThrows(IllegalArgumentException.class, () -> gas.merge(a, -1, b, 4));
        assertThrows(IllegalArgumentException.class, () -> gas.merge(a, 1, b, GasGrades.MAX_AMOUNT + 1));
        final GasGrade most = gas.merge(grade(PURITY, 100), GasGrades.MAX_AMOUNT, b, GasGrades.MAX_AMOUNT);
        assertEquals(70, shown(most, PURITY));
    }

    @Test
    void anotherRuleCountsItsShareInEachJoin() {
        final GasGrade foul = grade(TAINT, 60);
        assertEquals(60, shown(gas.merge(null, 7, foul, 1), TAINT), "one of eight is over a tenth");
        assertNull(gas.merge(null, 15, foul, 1), "one of sixteen is not");
    }

    @Test
    void eachQualeJoinsByItself() {
        final GasGrade hotAndPure = gas.with(grade(PURITY, 80), HEAT.id(), new JsonPrimitive(50)).getOrThrow().orElseThrow();
        final GasGrade mixed = gas.merge(hotAndPure, 1, grade(TAINT, 30), 1);
        assertEquals(List.of(40, 30, 30), List.of(shown(mixed, PURITY), shown(mixed, HEAT), shown(mixed, TAINT)));
    }

    @Test
    void aQualeNoLongerDeclaredStaysOnlyWhereBothAgree() {
        final GasGrade a = grade(PURITY, 90), b = grade(PURITY, 40), hot = gas.with(a, HEAT.id(), new JsonPrimitive(50)).getOrThrow().orElseThrow();
        definitions.setServer(new QualeSet(List.of(HEAT)), Map.of());
        assertNull(gas.merge(a, 1, b, 1));
        assertNull(gas.merge(a, 1, null, 1));
        final GasGrade cooler = gas.merge(hot, 1, a, 1);
        assertEquals(30, shown(cooler, HEAT));
        assertEquals(Optional.empty(), gas.value(cooler, PURITY.id()));
        definitions.setServer(new QualeSet(List.of(HEAT, PURITY)), Map.of());
        assertEquals(90, shown(cooler, PURITY), "back with its file");
    }

    @Test
    void aQualeThatLeftGasMixesNoMore() {
        final GasGrade a = grade(PURITY, 90), b = grade(PURITY, 40);
        definitions.setServer(new QualeSet(List.of(quale("p:purity", "percentage", "\"fluid\"", "\"weighted\"", 0))), Map.of());
        assertNull(gas.merge(a, 1, b, 1));
        assertEquals(0, shown(a, PURITY));
    }

    @Test
    void aShapeThatShrankHoldsAnOldFigure() {
        final GasGrade a = grade(PURITY, 90), b = grade(PURITY, 100);
        definitions.setServer(new QualeSet(List.of(TestQualia.quale("p:purity", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":0,\"max\":50},\"carriers\":[\"gas\"],\"combine\":\"weighted\"}"))), Map.of());
        assertEquals(50, shown(a, PURITY));
        assertSame(grade(PURITY, 50), gas.merge(a, 1, b, 1));
        assertSame(grade(PURITY, 25), gas.merge(b, 1, null, 1), "it counts as what it shows");
        final Values.Merge.Joined held = gas.held(a, q -> true);
        assertEquals(Map.of(PURITY.id(), 50), held.values().map());
        assertNull(held.remainder());
    }

    @Test
    void whatIsNotForGasIsNeverInAGrade() {
        assertTrue(gas.with(null, VISCOSITY.id(), new JsonPrimitive(5)).error().orElseThrow().message().contains("does not sit on gas"));
        assertTrue(gas.with(null, TestQualia.id("p:gone"), new JsonPrimitive(5)).error().isPresent());
        assertTrue(gas.with(null, PURITY.id(), new JsonPrimitive("much")).error().isPresent());
        assertSame(grade(PURITY, 40), gas.from(QualiaValues.of(Map.of(PURITY.id(), 40, VISCOSITY.id(), 70)), null));
        assertNull(gas.from(QualiaValues.of(Map.of(VISCOSITY.id(), 70)), null));
        assertNull(gas.from(QualiaValues.of(Map.of(HEAT.id(), 10)), null), "a default stored before it was one");
        assertEquals(0, shown(grade(PURITY, 40), VISCOSITY));
    }

    @Test
    void aTankGivesBackWhatItTook() {
        final GasGrade mixed = gas.merge(grade(PURITY, 40), 7, grade(PURITY, 90), 1);
        final Values.Merge.Joined held = gas.held(mixed, TANK);
        assertEquals(Map.of(PURITY.id(), 46), held.values().map());
        assertNotNull(held.remainder());
        assertSame(mixed, gas.from(held.values(), held.remainder()));
        assertSame(grade(PURITY, 46), gas.from(held.values(), null), "without its tag only the shown value is known");
        assertNull(gas.held(grade(PURITY, 46), TANK).remainder(), "nothing is left over of a whole value");
        final GasGrade little = gas.merge(grade(PURITY, 0), 255, grade(PURITY, 1), 1);
        final Values.Merge.Joined hair = gas.held(little, TANK);
        assertNull(hair.values(), "it shows the default");
        assertSame(little, gas.from(hair.values(), hair.remainder()), "and yet the hair is kept");
        assertNull(gas.held(grade(HEAT, 70), TANK).values(), "a quale for gas alone does not enter a tank");
        assertEquals(Map.of(HEAT.id(), 70), gas.held(grade(HEAT, 70), q -> q.carries(Carrier.GAS)).values().map());
    }

    /** The tag beside a tank is one that Heddle's merger reads, whatever the tank holds. */
    @Test
    void whatWasGasMixesInATankWithItsFraction() {
        final Values.Merge.Joined a = gas.held(gas.merge(grade(PURITY, 40), 1, grade(PURITY, 41), 1), TANK), b = gas.held(gas.merge(grade(PURITY, 42), 1, grade(PURITY, 43), 1), TANK);
        final List<MergePortion<QualiaValues>> tanks = List.of(new MergePortion<>(a.values(), 1000, a.remainder()), new MergePortion<>(b.values(), 3000, b.remainder()));
        final Values.Merge.Joined both = (Values.Merge.Joined) Values.merge(tanks, MergeKind.GAS, definitions.server().lookup(), 1);
        assertEquals(Map.of(PURITY.id(), 42), both.values().map(), "40.5 and three times 42.5");
        assertSame(grade(PURITY, 42), gas.from(both.values(), both.remainder()), "is 42 to the last hair");
    }

    @Test
    void aHairUnderAWholeValueShowsAsTheWholeOne() {
        final GasGrade under = gas.merge(grade(PURITY, 40), 99, grade(PURITY, 39), 1);
        assertNotSame(grade(PURITY, 40), under);
        assertEquals(40, shown(under, PURITY));
        final Values.Merge.Joined held = gas.held(under, TANK);
        assertEquals(Map.of(PURITY.id(), 40), held.values().map());
        assertNull(held.remainder(), "the tank has the whole value");
        assertEquals(39, shown(gas.merge(grade(PURITY, 40), 9, grade(PURITY, 39), 1), PURITY), "39.9 is not a hair");
    }

    @Test
    void halvesGoToTheEvenOne() {
        assertEquals(List.of(0L, 2L, 2L, 0L, -2L), List.of(Grades.nearest(1, 2), Grades.nearest(3, 2), Grades.nearest(5, 2), Grades.nearest(-1, 2), Grades.nearest(-3, 2)));
        assertEquals(List.of(1L, 2L, -1L), List.of(Grades.nearest(4, 3), Grades.nearest(5, 3), Grades.nearest(-4, 3)));
    }

    @Test
    void theSavedFormGivesTheSameObject() {
        final GasGrade mixed = gas.merge(grade(PURITY, 40), 7, grade(HEAT, 90), 1);
        final var saved = gas.codec().encodeStart(JsonOps.INSTANCE, mixed).getOrThrow();
        assertEquals("{\"format\":1,\"figures\":{\"p:heat\":81920,\"p:purity\":143360}}", saved.toString());
        assertSame(mixed, gas.codec().parse(JsonOps.INSTANCE, saved).getOrThrow());
        assertSame(mixed, gas.codec().parse(NbtOps.INSTANCE, gas.codec().encodeStart(NbtOps.INSTANCE, mixed).getOrThrow()).getOrThrow());
        for (final String bad : List.of("{\"format\":2,\"figures\":{\"p:heat\":5}}", "{\"format\":1,\"figures\":{}}", "{\"figures\":{\"p:heat\":5}}", "{\"format\":1,\"figures\":{\"p:heat\":4611686018427387904}}",
                "{\"format\":1,\"figures\":{\"p:heat\":" + (((long) Integer.MAX_VALUE + 1) * Grade.STEPS - 1) + "}}")) {
            assertTrue(gas.codec().parse(JsonOps.INSTANCE, JsonParser.parseString(bad)).error().isPresent(), bad);
        }
    }

    /** Single layers wander through a closed room for as long as a cloud lives: the mean stays, and every cell ends showing it. */
    @Test
    void aCloudNeitherLosesNorGains() {
        for (final int[] c : new int[][] {{50, 30, 4, 40}, {100, 0, 4, 50}, {1, 3, 4, 2}, {50, 30, 6, 40}}) {
            for (int seed = 1; seed <= 3; seed++) {
                final Room room = new Room(6, c[2], grade(PURITY, c[0]), grade(PURITY, c[1]), seed);
                final double before = room.mean();
                for (int i = 0; i < 600_000; i++) room.step();
                assertEquals(before, room.mean(), 0.05, "the mean of " + c[0] + " and " + c[1] + ", seed " + seed);
                for (int i = 0; i < room.grades.length; i++) {
                    if (room.layers[i] > 0) assertEquals(c[3], shown(room.grades[i], PURITY), "a cell of " + c[0] + " and " + c[1] + ", seed " + seed);
                }
            }
        }
    }

    /** Gas streams one way through a long corridor. Each cell stays a hair behind the one before, and none may show it. */
    @Test
    void aStreamKeepsItsValue() {
        for (final int[] c : new int[][] {{0, 100}, {100, 0}}) {
            final int cells = 30, full = 7;
            final Random random = new Random(7);
            final int[] layers = new int[cells];
            final GasGrade[] grades = new GasGrade[cells];
            final GasGrade fed = grade(PURITY, c[1]);
            java.util.Arrays.fill(layers, full);
            java.util.Arrays.fill(grades, grade(PURITY, c[0]));
            for (int i = 0; i < 1_000_000; i++) {
                final int from = random.nextInt(cells + 1) - 1, to = from + 1;
                if (from >= 0 && layers[from] < full || to < cells && layers[to] == 8) continue;
                if (to < cells) {
                    grades[to] = gas.merge(grades[to], layers[to], from < 0 ? fed : grades[from], 1);
                    layers[to]++;
                }
                if (from >= 0) layers[from]--;
            }
            for (final GasGrade g : grades) assertEquals(c[1], shown(g, PURITY), c[0] + " washed out by " + c[1]);
        }
    }

    private final class Room {
        private final int size;
        private final int[] layers;
        private final GasGrade[] grades;
        private final Random random;

        private Room(final int size, final int fill, final GasGrade a, final GasGrade b, final long seed) {
            this.size = size;
            this.layers = new int[size * size * size];
            this.grades = new GasGrade[layers.length];
            this.random = new Random(seed);
            for (int i = 0; i < layers.length; i++) {
                layers[i] = fill;
                grades[i] = i < layers.length / 2 ? a : b;
            }
        }

        private void step() {
            final int from = random.nextInt(layers.length), way = random.nextInt(6);
            final int row = way < 2 ? 1 : way < 4 ? size : size * size, at = from / row % size + (way % 2 == 0 ? 1 : -1);
            if (at < 0 || at >= size) return;
            final int to = from + (way % 2 == 0 ? row : -row);
            if (layers[from] == 0 || layers[to] == 8) return;
            grades[to] = gas.merge(grades[to], layers[to], grades[from], 1);
            layers[to]++;
            layers[from]--;
        }

        private double mean() {
            double sum = 0;
            int all = 0;
            for (int i = 0; i < layers.length; i++) {
                sum += layers[i] * (double) Grade.figures(grades[i]).getOrDefault(PURITY.id(), 0L);
                all += layers[i];
            }
            return sum / all / Grade.STEPS;
        }
    }
}
