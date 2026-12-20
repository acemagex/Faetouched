package dev.acemagex.qualia.shape;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Combining;
import dev.acemagex.qualia.api.Portion;
import dev.acemagex.qualia.api.Shape;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The labels shape: its stored form, landing by groups, union and shared with and without a share, tests and writes. */
class LabelsTest {

    /** a = bit 0, b = 1, weak = 2, strong = 3; group [weak, strong]. */
    private static final Shape S = LabelsShape.parse(TestQualia.json(
            "{\"type\":\"labels\",\"labels\":[\"a\",\"b\",\"weak\",\"strong\"],\"groups\":[[\"weak\",\"strong\"]]}")).getOrThrow();
    private static final int A = 1, B = 2, WEAK = 4, STRONG = 8;

    private static int parse(final String json) {
        return S.parse(JsonParser.parseString(json)).getOrThrow();
    }

    private static boolean refused(final String json) {
        return S.parse(JsonParser.parseString(json)).error().isPresent();
    }

    @Test
    void storedFormAndWrittenFormBothWays() {
        assertEquals(0, S.min());
        assertEquals(15, S.max());
        assertFalse(S.ordered());
        assertEquals(A | WEAK, parse("[\"weak\",\"a\"]"));
        assertEquals(B, parse("\"b\""), "a single ID for one label");
        assertEquals(0, parse("[]"));
        assertEquals("[\"a\",\"weak\"]", S.written(A | WEAK).toString(), "always a list, in the order of labels");
        assertEquals("[]", S.written(0).toString());
        assertTrue(refused("[\"c\"]"), "an unknown label");
        assertTrue(refused("[\"weak\",\"strong\"]"), "two labels of one group can never be stored");
        assertTrue(refused("3"), "not a label");
        for (int v = 0; v <= S.max(); v++) assertEquals(S.land(v), S.parse(S.written(v)).getOrThrow(), "round trip of " + v);
    }

    @Test
    void readsAsHowManyLabelsAndHasNoWayBackFromANumber() {
        assertEquals(2.0, S.read(A | STRONG));
        assertTrue(S.fromNumber(2).isEmpty());
        assertTrue(S.fromScore(0.5).isEmpty());
    }

    @Test
    void landingKeepsEachGroupsStrongest() {
        assertEquals(A | STRONG, S.land(A | WEAK | STRONG));
        assertEquals(WEAK, S.land(WEAK));
        assertEquals(A, S.land(A | 16 | 32), "bits of no label are dropped");
    }

    @Test
    void unionAndShared() {
        assertEquals(A | B, S.combine(Combining.of("union"), List.of(new Portion(A, 1), new Portion(B, 1))), "both labels on the output");
        assertEquals(A, S.combine(Combining.of("shared"), List.of(new Portion(A | B, 1), new Portion(A, 1))), "only labels every side holds");
        assertEquals(0, S.combine(Combining.of("shared"), List.of(new Portion(A, 1), new Portion(0, 1000))), "a plain side takes part at the default and strips them");
        assertEquals(A | B, S.combine(Combining.of("union"), List.of(new Portion(A, 1), new Portion(B, 0))), "amounts are ignored with no share");
    }

    @Test
    void aGroupsStrongestUnderEachRule() {
        assertEquals(STRONG, S.combine(Combining.of("union"), List.of(new Portion(WEAK, 1), new Portion(STRONG, 1))), "a stronger label removes the weaker one");
        assertEquals(STRONG, S.combine(Combining.of("shared"), List.of(new Portion(STRONG | A, 1), new Portion(STRONG, 1))));
    }

    @Test
    void unionWithAShare() {
        assertEquals(A, S.combine(new Combining("union", 10), List.of(new Portion(A, 91), new Portion(B, 9))), "a side just under the share brings no label");
        assertEquals(A | B, S.combine(new Combining("union", 10), List.of(new Portion(A, 90), new Portion(B, 10))), "exactly at the share it does");
        assertEquals(A | B, S.combine(new Combining("union", 10), List.of(new Portion(A, 90), new Portion(B, 5), new Portion(B, 5))), "two small sides carrying it together reach the share");
    }

    @Test
    void sharedWithAShare() {
        assertEquals(A, S.combine(new Combining("shared", 10), List.of(new Portion(A, 91), new Portion(0, 9))), "a side lacking it just under the share does not strip it");
        assertEquals(0, S.combine(new Combining("shared", 10), List.of(new Portion(A, 90), new Portion(0, 10))), "exactly at the share it does");
        assertEquals(0, S.combine(new Combining("shared", 10), List.of(new Portion(A, 90), new Portion(B, 5), new Portion(0, 5))), "small sides lacking it together reach the share");
    }

    @Test
    void tests() {
        assertTrue(S.test("has", new JsonPrimitive("a")).getOrThrow().test(A | B));
        assertTrue(S.test("has", JsonParser.parseString("[\"a\",\"b\"]")).getOrThrow().test(A | B), "a list means all of them");
        assertFalse(S.test("has", JsonParser.parseString("[\"a\",\"b\"]")).getOrThrow().test(A));
        assertTrue(S.test("has", JsonParser.parseString("[\"weak\",\"strong\"]")).error().isEmpty(), "has takes any labels, even two of a group");
        assertTrue(S.test("exactly", JsonParser.parseString("[\"a\"]")).getOrThrow().test(A));
        assertFalse(S.test("exactly", JsonParser.parseString("[\"a\"]")).getOrThrow().test(A | B), "exactly compares the whole set");
        assertTrue(S.test("at_least", new JsonPrimitive("a")).error().isPresent(), "unordered: no at_least");
    }

    @Test
    void writesLandAfter() {
        assertEquals(STRONG | A, S.land(S.write("add", new JsonPrimitive("strong")).getOrThrow().applyAsInt(WEAK | A)), "adding strong to weak leaves strong");
        assertEquals(WEAK, S.land(S.write("add", new JsonPrimitive("weak")).getOrThrow().applyAsInt(WEAK)));
        assertEquals(A, S.write("remove", JsonParser.parseString("[\"weak\",\"strong\"]")).getOrThrow().applyAsInt(A | STRONG), "remove may name two labels of one group");
        assertEquals(B, S.write("replace", new JsonPrimitive("b")).getOrThrow().applyAsInt(A | STRONG));
        assertTrue(S.write("add", JsonParser.parseString("[\"weak\",\"strong\"]")).error().isPresent(), "add takes only a value that could be stored");
        assertTrue(S.write("toggle", new JsonPrimitive("a")).error().isPresent());
    }

    @Test
    void theEmptySetHasItsOwnText() {
        assertEquals("none", S.display(TestQualia.id("p:q"), 0).getString());
    }

    @Test
    void settingsRefusals() {
        final StringBuilder thirty = new StringBuilder();
        for (int i = 0; i < 30; i++) thirty.append(i == 0 ? "" : ",").append("\"l").append(i).append('"');
        assertTrue(LabelsShape.parse(TestQualia.json("{\"labels\":[" + thirty + "]}")).error().isEmpty(), "30 labels");
        final String r31 = LabelsShape.parse(TestQualia.json("{\"labels\":[" + thirty + ",\"l30\"]}")).error().orElseThrow().message();
        assertTrue(r31.contains("at most 30"), "the 31st is refused naming the cap: " + r31);
        assertTrue(LabelsShape.parse(TestQualia.json("{\"labels\":[]}")).error().isPresent(), "none");
        assertTrue(LabelsShape.parse(TestQualia.json("{\"labels\":[\"a\",\"a\"]}")).error().isPresent(), "a repeat");
        assertTrue(LabelsShape.parse(TestQualia.json("{\"labels\":[\"a\",\"b\"],\"groups\":[[\"a\"]]}")).error().isPresent(), "a group of one");
        assertTrue(LabelsShape.parse(TestQualia.json("{\"labels\":[\"a\",\"b\"],\"groups\":[[\"a\",\"c\"]]}")).error().isPresent(), "a group naming an unknown label");
        assertTrue(LabelsShape.parse(TestQualia.json("{\"labels\":[\"a\",\"b\",\"c\"],\"groups\":[[\"a\",\"b\"],[\"b\",\"c\"]]}")).error().isPresent(), "a label in two groups");
    }
}
