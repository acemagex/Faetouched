package dev.acemagex.qualia.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Shape;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Each shape's stored form, order, reading, way back, score, rounding and written form. */
class ShapesTest {

    private static Shape levels(final String settings) {
        return LevelsShape.parse(TestQualia.json(settings)).getOrThrow();
    }

    private static Shape number(final String settings) {
        return NumberShape.parse(TestQualia.json(settings)).getOrThrow();
    }

    private static final Shape PERCENT = PercentageShape.parse(TestQualia.json("{\"type\":\"percentage\"}")).getOrThrow();

    @Test
    void levelsStoredFormAndReading() {
        final Shape s = levels("{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]}");
        assertEquals(1, s.min());
        assertEquals(3, s.max());
        assertTrue(s.ordered());
        assertEquals(2.0, s.read(2));
        assertEquals(2, s.parse(new JsonPrimitive("fair")).getOrThrow());
        assertEquals("clean", s.written(3).getAsString());
        assertTrue(s.parse(new JsonPrimitive(2)).error().isPresent(), "a position number is refused: data writes step names");
        assertTrue(s.parse(new JsonPrimitive("fine")).error().isPresent());
        assertEquals(3, s.fromNumber(9.0).getAsInt());
        assertEquals(1, s.fromNumber(-4.0).getAsInt());
        assertEquals(2, s.fromNumber(2.99).getAsInt());
    }

    @Test
    void levelsEvenThresholdsAtTheEdges() {
        final Shape s = levels("{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]}");
        assertEquals(1, s.fromScore(0.0).getAsInt());
        assertEquals(1, s.fromScore(0.3333).getAsInt(), "just under 1/3 is still the first step");
        assertEquals(2, s.fromScore(1.0 / 3.0).getAsInt(), "exactly 1/3 is the second");
        assertEquals(2, s.fromScore(0.6666).getAsInt());
        assertEquals(3, s.fromScore(2.0 / 3.0).getAsInt());
        assertEquals(3, s.fromScore(0.72).getAsInt(), "the sketch's Stint example: 0.72 meets 2/3, clean");
        assertEquals(3, s.fromScore(1.0).getAsInt());
    }

    @Test
    void levelsWrittenThresholds() {
        final Shape s = levels("{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"],\"thresholds\":[0,0.5,0.9]}");
        assertEquals(1, s.fromScore(0.49).getAsInt());
        assertEquals(2, s.fromScore(0.5).getAsInt());
        assertEquals(2, s.fromScore(0.89).getAsInt());
        assertEquals(3, s.fromScore(0.9).getAsInt());
    }

    @Test
    void levelsRefusals() {
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"one\"]}")).error().isPresent(), "one step");
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"a\",\"a\"]}")).error().isPresent(), "a step twice");
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"A\",\"b\"]}")).error().isPresent(), "a capital letter");
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"a\",\"b\"],\"thresholds\":[0.1,0.5]}")).error().isPresent(), "first threshold not 0");
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"a\",\"b\"],\"thresholds\":[0,0]}")).error().isPresent(), "not rising");
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"a\",\"b\"],\"thresholds\":[0]}")).error().isPresent(), "one per step");
        assertTrue(LevelsShape.parse(TestQualia.json("{\"steps\":[\"a\",\"b\"],\"colour\":1}")).error().isPresent(), "an unknown setting");
    }

    @Test
    void percentageScoreAndTheFloatingPointGuard() {
        assertEquals(0, PERCENT.min());
        assertEquals(100, PERCENT.max());
        assertEquals(28.999999999999996, 0.29 * 100, "the case the guard is for");
        assertEquals(29, PERCENT.fromScore(0.29).getAsInt());
        assertEquals(57, PERCENT.fromScore(0.57).getAsInt());
        assertEquals(70, PERCENT.fromScore(0.7).getAsInt());
        assertEquals(70, PERCENT.fromScore(0.709).getAsInt());
        assertEquals(100, PERCENT.fromScore(1.0).getAsInt());
        assertEquals(0, PERCENT.fromScore(0.0).getAsInt());
    }

    @Test
    void percentageWrittenForms() {
        assertEquals(70, PERCENT.parse(new JsonPrimitive(70)).getOrThrow());
        assertEquals(70, PERCENT.parse(new JsonPrimitive("70")).getOrThrow());
        assertEquals(70, PERCENT.parse(new JsonPrimitive("70%")).getOrThrow());
        assertEquals(70, PERCENT.parse(JsonParser.parseString("70.0")).getOrThrow());
        assertTrue(PERCENT.parse(new JsonPrimitive(70.5)).error().isPresent(), "a percentage is whole");
        assertTrue(PERCENT.parse(new JsonPrimitive(101)).error().isPresent());
        assertTrue(PERCENT.parse(new JsonPrimitive(-1)).error().isPresent());
        assertTrue(PERCENT.parse(new JsonPrimitive("fair")).error().isPresent());
        assertEquals(70, PERCENT.written(70).getAsInt());
        assertEquals("70%", PERCENT.display(TestQualia.id("p:q"), 70).getString());
    }

    @Test
    void numberStoredInItsSmallestUnit() {
        final Shape s = number("{\"type\":\"number\",\"min\":0,\"max\":10,\"decimals\":1}");
        assertEquals(0, s.min());
        assertEquals(100, s.max());
        assertEquals(2.5, s.read(25));
        assertEquals(25, s.parse(new JsonPrimitive(2.5)).getOrThrow());
        assertEquals(25, s.parse(new JsonPrimitive("2.50")).getOrThrow(), "trailing zeros add no precision");
        assertTrue(s.parse(new JsonPrimitive(2.55)).error().isPresent(), "more decimals than stored is refused, not rounded");
        assertTrue(s.parse(new JsonPrimitive(10.1)).error().isPresent(), "outside the bounds");
        assertEquals("2.5", s.written(25).getAsString());
        assertEquals("10.0", s.display(TestQualia.id("p:q"), 100).getString());
        assertEquals(50, s.fromScore(0.5).getAsInt());
        assertEquals(29, s.fromNumber(2.99).getAsInt());
    }

    @Test
    void numberFloorsTowardTheLowerNumberBelowZero() {
        final Shape s = number("{\"type\":\"number\",\"min\":-5,\"max\":5,\"decimals\":1}");
        assertEquals(-50, s.min());
        assertEquals(-26, s.fromNumber(-2.55).getAsInt(), "-2.55 in tenths lands on -2.6, not -2.5 (no truncation toward zero)");
        assertEquals(-26, s.fromNumber(-2.6).getAsInt(), "a negative whole stored number stays itself");
        assertEquals(-25, s.fromNumber(-2.5).getAsInt());
        assertEquals(-50, s.fromScore(0.0).getAsInt());
        assertEquals(0, s.fromScore(0.5).getAsInt());
        assertEquals(-50, s.fromNumber(-99).getAsInt());
        assertEquals(-7.000000000000001, -0.07 * 100, "the case below zero the guard is for");
        assertEquals(-7, Landing.floor(-0.07 * 100), "-7.000000000000001 snaps to -7: without the guard it would floor to -8");
        assertEquals(-30, Landing.floor(-29.5));
        assertEquals(999_999_999L, Landing.floor(999_999_999.6), "near the int bounds the guard never rounds to nearest");
        assertEquals(2_147_483_646L, Landing.floor(2_147_483_646.9));
    }

    @Test
    void numberRefusals() {
        assertTrue(NumberShape.parse(TestQualia.json("{\"max\":5}")).error().isPresent(), "min required");
        assertTrue(NumberShape.parse(TestQualia.json("{\"min\":5,\"max\":5}")).error().isPresent(), "min below max");
        assertTrue(NumberShape.parse(TestQualia.json("{\"min\":0,\"max\":5,\"decimals\":5}")).error().isPresent(), "at most 4 decimals");
        assertTrue(NumberShape.parse(TestQualia.json("{\"min\":0,\"max\":5,\"decimals\":1.5}")).error().isPresent(), "decimals is whole");
        assertTrue(NumberShape.parse(TestQualia.json("{\"min\":0.25,\"max\":5,\"decimals\":1}")).error().isPresent(), "a bound with more places than stored");
        assertTrue(NumberShape.parse(TestQualia.json("{\"min\":0,\"max\":1000000,\"decimals\":4}")).error().isPresent(), "stored bounds past an int");
        assertFalse(NumberShape.parse(TestQualia.json("{\"min\":0,\"max\":100000,\"decimals\":4}")).error().isPresent(), "1e9 still fits");
    }

    @Test
    void writtenRoundTripsForEveryStoredValue() {
        for (final Shape s : new Shape[] {levels("{\"steps\":[\"a\",\"b\",\"c\",\"d\"]}"), PERCENT, number("{\"min\":-3,\"max\":3,\"decimals\":2}")}) {
            for (int v = s.min(); v <= s.max(); v++) {
                assertEquals(v, s.parse(s.written(v)).getOrThrow(), s.type() + " " + v);
                assertEquals(v, s.fromNumber(s.read(v)).getAsInt(), s.type() + " reading and way back " + v);
            }
        }
    }

    /**
     * Proves {@link Shape#namedValues()} and the default unstyled {@link Shape#summary(ResourceLocation)} across every
     * shape kind: levels (including more than eight steps) and labels list their named values in order, a percentage
     * and wide number give empty named values and a range, a short range of eight values lists them all while nine gives
     * a range, and {@code test:origin}'s unordered marks 0 to 2 list as "0, 1, 2" instead of a bit mask (B-114, H7).
     */
    @Test
    void namedValuesAndUnstyledSummaries() {
        final ResourceLocation q = TestQualia.id("p:q");

        final Shape cut = levels("{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]}");
        assertEquals(List.of(1, 2, 3), cut.namedValues());
        final Component cutSummary = cut.summary(q);
        assertEquals("rough, fair, clean", cutSummary.getString());
        assertTrue(cutSummary.getStyle().isEmpty(), "Shape.summary returns an unstyled component");

        final Shape nineLevels = levels("{\"type\":\"levels\",\"steps\":[\"s1\",\"s2\",\"s3\",\"s4\",\"s5\",\"s6\",\"s7\",\"s8\",\"s9\"]}");
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9), nineLevels.namedValues());
        assertEquals("s1, s2, s3, s4, s5, s6, s7, s8, s9", nineLevels.summary(q).getString(),
                "named values are listed even when there are more than eight");

        final Shape marks = LabelsShape.parse(TestQualia.json(
                "{\"type\":\"labels\",\"labels\":[\"a\",\"b\",\"weak\",\"strong\"],\"groups\":[[\"weak\",\"strong\"]]}")).getOrThrow();
        assertEquals(List.of(1, 2, 4, 8), marks.namedValues());
        final Component marksSummary = marks.summary(q);
        assertEquals("a, b, weak, strong", marksSummary.getString());
        assertTrue(marksSummary.getStyle().isEmpty());

        assertTrue(PERCENT.namedValues().isEmpty());
        final Component pctSummary = PERCENT.summary(q);
        assertEquals("from 0% to 100%", pctSummary.getString());
        assertTrue(pctSummary.getStyle().isEmpty());

        final Shape wideNum = number("{\"type\":\"number\",\"min\":0,\"max\":10,\"decimals\":1}");
        assertTrue(wideNum.namedValues().isEmpty());
        final Component wideNumSummary = wideNum.summary(q);
        assertEquals("from 0.0 to 10.0", wideNumSummary.getString());
        assertTrue(wideNumSummary.getStyle().isEmpty());

        final Shape eightNum = number("{\"type\":\"number\",\"min\":0,\"max\":7}");
        assertTrue(eightNum.namedValues().isEmpty());
        assertEquals("0, 1, 2, 3, 4, 5, 6, 7", eightNum.summary(q).getString());
        final Shape nineNum = number("{\"type\":\"number\",\"min\":0,\"max\":8}");
        assertEquals("from 0 to 8", nineNum.summary(q).getString());

        final Shape origin = TestQualia.quale("p:origin", "{\"format\":1,\"shape\":\"test:origin\",\"carriers\":[\"item\"]}").shape();
        assertTrue(origin.namedValues().isEmpty());
        final Component originSummary = origin.summary(TestQualia.id("p:origin"));
        assertEquals("0, 1, 2", originSummary.getString());
        assertTrue(originSummary.getStyle().isEmpty());
    }
}
