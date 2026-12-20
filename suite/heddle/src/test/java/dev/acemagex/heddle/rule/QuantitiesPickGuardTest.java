package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.4.0's sections 3b and 3c: min, max, difference, quotient, round, random, if as a quantity, pick, and the
 * guard against infinity. None of them needs the game.
 */
class QuantitiesPickGuardTest {

    private TypeLookup lookup;
    private Reader reader;
    private final RuleContext ctx = TestContexts.empty();
    private final List<String> ran = new ArrayList<>();
    private final AtomicInteger asked = new AtomicInteger();

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        reader = new Reader(lookup, null);
        // pack:log_<x> outcomes record their name; pack:counted is a quantity that counts how often it is asked (7);
        // pack:nan and pack:inf answer what their names say, as a mod's or a script's type might
        final Map<ResourceLocation, QuantityType> q = Map.of(
                id("counted"), (s, r) -> DataResult.success(new Builtins.Rule.Num(s, c -> { asked.incrementAndGet(); return 7.0; })),
                id("nan"), (s, r) -> DataResult.success(new Builtins.Rule.Num(s, c -> Double.NaN)),
                id("inf"), (s, r) -> DataResult.success(new Builtins.Rule.Num(s, c -> Double.POSITIVE_INFINITY)));
        final Map<ResourceLocation, dev.acemagex.heddle.api.OutcomeType> o = Map.of(
                id("log_a"), (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (c, out) -> ran.add("a"))),
                id("log_b"), (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (c, out) -> ran.add("b"))),
                id("log_c"), (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (c, out) -> ran.add("c"))));
        lookup.putSource(new TypeSource("test", Map.of(), q, o));
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("pack", path);
    }

    private double q(final String json, final RuleContext c) {
        return reader.quantity(JsonParser.parseString(json)).getOrThrow().value(c);
    }

    private double q(final String json) {
        return q(json, ctx);
    }

    private String error(final String json, final boolean outcome) {
        final DataResult<?> r = outcome ? reader.outcome(JsonParser.parseString(json)) : reader.quantity(JsonParser.parseString(json));
        assertTrue(r.error().isPresent(), "expected an error for " + json);
        return r.error().get().message();
    }

    private static RuleContext seeded(final long seed) {
        return TestContexts.builder().seed(seed).build();
    }

    // ---------- min, max, difference ----------

    @Test
    void minMaxDifference() {
        assertEquals(-2.0, q("{\"type\":\"min\",\"values\":[3,-2,5]}"));
        assertEquals(5.0, q("{\"type\":\"max\",\"values\":[3,-2,5]}"));
        assertEquals(4.0, q("{\"type\":\"min\",\"values\":[4]}"));
        assertEquals(-4.0, q("{\"type\":\"difference\",\"left\":3,\"right\":7}"));
        assertTrue(error("{\"type\":\"min\",\"values\":[]}", false).contains("values: needs one quantity or more"));
        assertTrue(error("{\"type\":\"difference\",\"left\":3}", false).contains("right: missing"));
    }

    // ---------- quotient ----------

    @Test
    void quotientAndItsFallback() {
        assertEquals(2.5, q("{\"type\":\"quotient\",\"dividend\":5,\"divisor\":2}"));
        assertEquals(0.0, q("{\"type\":\"quotient\",\"dividend\":5,\"divisor\":0}"), "by 0: the default fallback");
        assertEquals(-1.0, q("{\"type\":\"quotient\",\"dividend\":5,\"divisor\":0,\"fallback\":-1}"), "by 0: the given fallback");
        assertEquals(-1.0, q("{\"type\":\"quotient\",\"dividend\":0,\"divisor\":0,\"fallback\":-1}"), "0/0");
        assertEquals(9.0, q("{\"type\":\"quotient\",\"dividend\":1e308,\"divisor\":1e-10,\"fallback\":9}"), "an overflow: the fallback, not the guard's 0");
        assertTrue(error("{\"type\":\"quotient\",\"dividend\":1}", false).contains("divisor: missing"));
    }

    // ---------- round ----------

    @Test
    void roundModesAndSteps() {
        assertEquals(2.0, q("{\"type\":\"round\",\"value\":2.7,\"mode\":\"down\"}"));
        assertEquals(3.0, q("{\"type\":\"round\",\"value\":2.1,\"mode\":\"up\"}"));
        assertEquals(3.0, q("{\"type\":\"round\",\"value\":2.5}"), "nearest is the default; halves go up");
        assertEquals(-2.0, q("{\"type\":\"round\",\"value\":-2.5}"), "a negative half goes up too");
        assertEquals(-3.0, q("{\"type\":\"round\",\"value\":-2.1,\"mode\":\"down\"}"));
        assertEquals(15.0, q("{\"type\":\"round\",\"value\":13,\"step\":5,\"mode\":\"up\"}"));
        assertEquals(10.0, q("{\"type\":\"round\",\"value\":12.4,\"step\":5}"));
        assertEquals(15.0, q("{\"type\":\"round\",\"value\":12.5,\"step\":5}"));
        assertTrue(error("{\"type\":\"round\",\"value\":1,\"step\":0}", false).contains("step: a number above 0"));
        assertTrue(error("{\"type\":\"round\",\"value\":1,\"step\":-1}", false).contains("step: a number above 0"));
        assertTrue(error("{\"type\":\"round\",\"value\":1,\"mode\":\"sideways\"}", false).contains("mode: down, up or nearest"));
    }

    @Test
    void roundNearestIsExact() {
        assertEquals(0.0, Builtins.nearest(0.49999999999999994), "floor(x + 0.5) gives 1 here");
        assertEquals(4503599627370497.0, Builtins.nearest(4503599627370497.0), "an odd number above 2^52 stays");
        assertEquals(-1.0, Builtins.nearest(-1.5));
        assertEquals(0.0, Builtins.nearest(-0.5));
    }

    @Test
    void quotientEvaluatesTheDividendFirst() {
        // the order: dividend random(0, 1), divisor random(1, 2); dividend first gives d1 / (1 + d2), divisor first
        // would give d2 / (1 + d1), which differ for these draws
        final RandomSource order = new XoroshiroRandomSource(9L);
        final double d1 = order.nextDouble();
        final double d2 = order.nextDouble();
        final double got = q("{\"type\":\"quotient\",\"dividend\":{\"type\":\"random\"},\"divisor\":{\"type\":\"random\",\"min\":1,\"max\":2}}", seeded(9L));
        assertEquals(d1 / (1.0 + d2), got, 1e-12);
        assertTrue(Math.abs(d2 / (1.0 + d1) - got) > 1e-6, "the other order would answer differently: the case can tell");
        // and with the divisor 0 the dividend is still drawn: two draws
        final RuleContext c = seeded(6L);
        q("{\"type\":\"quotient\",\"dividend\":{\"type\":\"random\"},\"divisor\":{\"type\":\"product\",\"factors\":[{\"type\":\"random\"},0]}}", c);
        final RandomSource expected = new XoroshiroRandomSource(6L);
        expected.nextDouble();
        expected.nextDouble();
        assertEquals(expected.nextDouble(), c.random().nextDouble());
    }

    // ---------- random ----------

    @Test
    void randomFollowsTheSeededDraws() {
        final RuleContext c = seeded(5L);
        final RandomSource expected = new XoroshiroRandomSource(5L);
        for (int i = 0; i < 50; i++) {
            final double d = expected.nextDouble();
            assertEquals(10.0 + d * 10.0, q("{\"type\":\"random\",\"min\":10,\"max\":20}", c), 1e-12, "draw " + i);
        }
        final RuleContext c2 = seeded(5L);
        final RandomSource e2 = new XoroshiroRandomSource(5L);
        assertEquals(e2.nextDouble(), q("{\"type\":\"random\"}", c2), "0 to 1 by default");
    }

    @Test
    void wholeRandomReachesBothEnds() {
        boolean low = false;
        boolean high = false;
        final RuleContext c = seeded(11L);
        for (int i = 0; i < 2000; i++) {
            final double v = q("{\"type\":\"random\",\"min\":0,\"max\":100,\"whole\":true}", c);
            assertEquals(Math.rint(v), v, "whole");
            assertTrue(v >= 0 && v <= 100, "within the bounds: " + v);
            low |= v == 0.0;
            high |= v == 100.0;
        }
        assertTrue(low && high, "both ends reachable over 2000 draws");
        assertEquals(1.0, Builtins.randomBetween(0.0, 0.5, 3.5, true), "whole bounds are the whole numbers inside");
        assertEquals(3.0, Builtins.randomBetween(0.999999, 0.5, 3.5, true));
    }

    @Test
    void randomEdgesAnswerMin() {
        assertEquals(7.0, Builtins.randomBetween(0.4, 7, 3, false), "crossed bounds: min");
        assertEquals(7.0, Builtins.randomBetween(0.4, 7, 3, true), "crossed, whole: min (already whole)");
        assertEquals(0.0, Builtins.randomBetween(0.4, 0.2, 0.8, true), "no whole number between: min rounded to the nearest");
        assertEquals(1.0, Builtins.randomBetween(0.4, 0.6, 0.8, true));
        assertEquals(255091.07605255177, Builtins.randomBetween(0.9061169766395747, 255091.07605255177, 255091.07605255177, false), "equal bounds: min exactly");
        final double huge = Builtins.randomBetween(0.75, -1e308, 1e308, false);
        assertTrue(Double.isFinite(huge) && huge > 0, "bounds near the largest doubles do not overflow: " + huge);
        assertTrue(error("{\"type\":\"random\",\"whole\":\"yes\"}", false).contains("whole: true or false"));
    }

    @Test
    void randomAlwaysDrawsExactlyOnce() {
        final RuleContext c = seeded(3L);
        q("{\"type\":\"random\",\"min\":5,\"max\":1}", c); // crossed bounds still draw
        q("{\"type\":\"random\",\"min\":0.2,\"max\":0.8,\"whole\":true}", c); // no whole number: still a draw
        final RandomSource expected = new XoroshiroRandomSource(3L);
        expected.nextDouble();
        expected.nextDouble();
        assertEquals(expected.nextDouble(), c.random().nextDouble());
    }

    // ---------- if as a quantity ----------

    @Test
    void ifAsAQuantityEvaluatesOnlyTheBranchTaken() {
        final String yes = "{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}";
        final String no = "{\"type\":\"compare\",\"left\":3,\"op\":\"<\",\"right\":2}";
        assertEquals(7.0, q("{\"type\":\"if\",\"condition\":" + yes + ",\"then\":{\"type\":\"pack:counted\"},\"else\":{\"type\":\"pack:counted\"}}"));
        assertEquals(1, asked.get(), "only one branch was asked");
        assertEquals(4.0, q("{\"type\":\"if\",\"condition\":" + no + ",\"then\":{\"type\":\"pack:counted\"},\"else\":4}"));
        assertEquals(1, asked.get(), "the then branch was not asked");
        assertEquals(0.0, q("{\"type\":\"if\",\"condition\":" + no + ",\"then\":5}"), "else defaults to 0");
        // the branch not taken draws nothing: after it, the next draw is the stream's first
        final RuleContext c = seeded(8L);
        q("{\"type\":\"if\",\"condition\":" + yes + ",\"then\":3,\"else\":{\"type\":\"random\"}}", c);
        assertEquals(new XoroshiroRandomSource(8L).nextDouble(), c.random().nextDouble());
        assertTrue(error("{\"type\":\"if\",\"then\":1}", false).contains("condition: missing"));
        assertTrue(error("{\"type\":\"if\",\"condition\":" + yes + "}", false).contains("then: missing"));
    }

    // ---------- pick ----------

    private void pick(final String options, final RuleContext c) {
        reader.outcome(JsonParser.parseString("{\"type\":\"pick\",\"options\":" + options + "}")).getOrThrow().apply(c, Outputs.none());
    }

    @Test
    void pickRunsExactlyOneByWeight() {
        final String three = "[{\"weight\":1,\"outcome\":{\"type\":\"pack:log_a\"}},{\"weight\":2,\"outcome\":{\"type\":\"pack:log_b\"}},{\"weight\":1,\"outcome\":{\"type\":\"pack:log_c\"}}]";
        final RandomSource expected = new XoroshiroRandomSource(21L);
        final RuleContext c = seeded(21L);
        for (int i = 0; i < 300; i++) {
            final double d = expected.nextDouble();
            final String want = d < 0.25 ? "a" : d < 0.75 ? "b" : "c";
            ran.clear();
            pick(three, c);
            assertEquals(List.of(want), ran, "draw " + i + " = " + d);
        }
    }

    @Test
    void pickWeightsOfZeroAndBelowAreNeverChosen() {
        final String opts = "[{\"weight\":0,\"outcome\":{\"type\":\"pack:log_a\"}},{\"weight\":-5,\"outcome\":{\"type\":\"pack:log_b\"}},{\"weight\":{\"type\":\"pack:nan\"},\"outcome\":{\"type\":\"pack:log_c\"}},{\"weight\":3,\"outcome\":{\"type\":\"pack:log_a\"}}]";
        for (long seed = 0; seed < 50; seed++) pick(opts, seeded(seed));
        assertEquals(50, ran.size());
        assertTrue(ran.stream().allMatch("a"::equals), "only the weighted option runs: " + ran);
    }

    @Test
    void pickWithEveryWeightZeroRunsNothingButStillDraws() {
        final RuleContext c = seeded(4L);
        pick("[{\"weight\":0,\"outcome\":{\"type\":\"pack:log_a\"}},{\"weight\":0,\"outcome\":{\"type\":\"pack:log_b\"}}]", c);
        assertTrue(ran.isEmpty());
        final RandomSource expected = new XoroshiroRandomSource(4L);
        expected.nextDouble();
        assertEquals(expected.nextDouble(), c.random().nextDouble(), "exactly one draw, whatever the weights");
    }

    @Test
    void pickWithHugeWeightsStillRunsExactlyOne() {
        // two weights of 1e308 add up to infinity unless scaled; each must still be chosen about half the time
        final String opts = "[{\"weight\":1e308,\"outcome\":{\"type\":\"pack:log_a\"}},{\"weight\":1e308,\"outcome\":{\"type\":\"pack:log_b\"}}]";
        for (long seed = 0; seed < 40; seed++) pick(opts, seeded(seed));
        assertEquals(40, ran.size(), "one outcome each time");
        assertTrue(ran.contains("a") && ran.contains("b"), "both chosen: " + ran);
    }

    @Test
    void pickRefusals() {
        assertTrue(error("{\"type\":\"pick\",\"options\":[]}", true).contains("options: needs one option or more"));
        assertTrue(error("{\"type\":\"pick\"}", true).contains("options: missing"));
        assertTrue(error("{\"type\":\"pick\",\"options\":[{\"outcome\":[]}]}", true).contains("options[0]: weight: missing"));
        assertTrue(error("{\"type\":\"pick\",\"options\":[{\"weight\":1}]}", true).contains("options[0]: outcome: missing"));
        assertTrue(error("{\"type\":\"pick\",\"options\":[5]}", true).contains("options[0]: expected"));
    }

    // ---------- the guard against infinity ----------

    @Test
    void anOverflowingProductAnswersZero() {
        assertEquals(0.0, q("{\"type\":\"product\",\"factors\":[1e200,1e200]}"));
        assertEquals(5.0, q("{\"type\":\"sum\",\"terms\":[{\"type\":\"product\",\"factors\":[1e200,1e200]},5]}"), "the guard acts at each level");
    }

    @Test
    void aModTypeAnsweringNaNOrInfinityAnswersZero() {
        assertEquals(0.0, q("{\"type\":\"pack:nan\"}"));
        assertEquals(0.0, q("{\"type\":\"pack:inf\"}"));
        assertEquals(0.0, q("{\"type\":\"pack:inf\",\"subject\":\"a\"}"), "focused on a missing subject: the stand-in");
    }

    @Test
    void aLargeFiniteNumberIsLeftAlone() {
        assertEquals(1e300, q("{\"type\":\"product\",\"factors\":[1e150,1e150]}"), 1e286, "finite, kept (within rounding)");
        assertEquals(-1e300, q("{\"type\":\"difference\",\"left\":0,\"right\":1e300}"));
    }

    @Test
    void aQuotientFallbackThatIsItselfInfiniteIsGuarded() {
        assertEquals(0.0, q("{\"type\":\"quotient\",\"dividend\":1,\"divisor\":0,\"fallback\":{\"type\":\"pack:inf\"}}"));
    }
}
