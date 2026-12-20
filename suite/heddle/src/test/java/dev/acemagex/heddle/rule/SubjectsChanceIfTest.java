package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.Subject;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.4.0's additions that need no game: the {@code "subject"} key (read, checked, taken off the settings, kept in
 * the source), a missing subject's stand-ins, the random source and {@code chance}, and {@code if}. A present subject
 * needs a real stack or entity, which cannot be made without the game's bootstrap: those facts are the test world's
 * (H6, docs/testing.md).
 */
class SubjectsChanceIfTest {

    private static final ResourceLocation SPY_C = ResourceLocation.fromNamespaceAndPath("pack", "spy_condition");
    private static final ResourceLocation SPY_Q = ResourceLocation.fromNamespaceAndPath("pack", "spy_quantity");
    private static final ResourceLocation SPY_O = ResourceLocation.fromNamespaceAndPath("pack", "spy_outcome");

    private TypeLookup lookup;
    private Reader reader;
    /** The settings each spy type was handed, and how many times the spy outcome ran. */
    private final List<JsonObject> seen = new ArrayList<>();
    private int ran;

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        final ConditionType c = (s, r) -> {
            seen.add(s);
            return DataResult.success(new Builtins.Rule.Cond(s, ctx -> Verdict.yes()));
        };
        final QuantityType q = (s, r) -> {
            seen.add(s);
            return DataResult.success(new Builtins.Rule.Num(s, ctx -> 7.0));
        };
        final OutcomeType o = (s, r) -> {
            seen.add(s);
            return DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> ran++));
        };
        lookup.registerJava(RuleKind.CONDITION, SPY_C, c);
        lookup.registerJava(RuleKind.QUANTITY, SPY_Q, q);
        lookup.registerJava(RuleKind.OUTCOME, SPY_O, o);
        lookup.fixJava();
        reader = new Reader(lookup, null);
    }

    private static JsonElement json(final String text) {
        return JsonParser.parseString(text);
    }

    private static String key(final Verdict v) {
        return ((TranslatableContents) v.reason().orElseThrow().getContents()).getKey();
    }

    private static String error(final DataResult<?> r) {
        assertTrue(r.error().isPresent(), "expected an error, got " + r);
        return r.error().get().message();
    }

    private static RuleContext seeded(final long seed) {
        return TestContexts.builder().seed(seed).build();
    }

    // ---------- the "subject" key ----------

    @Test
    void subjectIsTakenOffTheSettingsAndKeptInTheSource() {
        final String text = "{\"type\":\"pack:spy_condition\",\"subject\":\"parent_a\",\"x\":1}";
        final Condition c = reader.condition(json(text)).getOrThrow();
        assertEquals(1, seen.size());
        assertFalse(seen.get(0).has("subject"), "the type must never see the key");
        assertTrue(seen.get(0).has("x"));
        assertEquals(json(text), c.source(), "the source is the JSON as written");
        assertTrue(json(text).getAsJsonObject().has("subject"), "the caller's JSON is not changed");
        reader.quantity(json("{\"type\":\"pack:spy_quantity\",\"subject\":\"gas_a\"}")).getOrThrow();
        reader.outcome(json("{\"type\":\"pack:spy_outcome\",\"subject\":\"offspring\"}")).getOrThrow();
        assertFalse(seen.get(1).has("subject"));
        assertFalse(seen.get(2).has("subject"));
    }

    @Test
    void badSubjectNamesAreRefused() {
        for (final String bad : new String[] {"1", "\"\"", "\"Parent\"", "\"a-b\"", "\"a b\"", "[\"a\"]", "\"" + "a".repeat(65) + "\""}) {
            final String m = error(reader.condition(json("{\"type\":\"pack:spy_condition\",\"subject\":" + bad + "}")));
            assertTrue(m.startsWith("subject:"), m);
        }
        assertTrue(reader.condition(json("{\"type\":\"pack:spy_condition\",\"subject\":\"" + "a".repeat(64) + "\"}")).result().isPresent());
        // nested: the path reaches the pack maker
        final String m = error(reader.condition(json("{\"type\":\"all\",\"conditions\":[{\"type\":\"pack:spy_condition\",\"subject\":\"X\"}]}")));
        assertTrue(m.startsWith("heddle:all: conditions[0]: subject:"), m);
    }

    @Test
    void anUnknownTypeWithASubjectStillReads() {
        assertTrue(reader.condition(json("{\"type\":\"pack:nobody\",\"subject\":\"a\"}")).result().isPresent());
    }

    @Test
    void aMissingSubjectAnswersAsAStandIn() {
        final RuleContext ctx = TestContexts.empty();
        final Verdict v = reader.condition(json("{\"type\":\"pack:spy_condition\",\"subject\":\"parent_a\"}")).getOrThrow().test(ctx);
        assertFalse(v.passed());
        assertEquals("heddle.rule.no_subject", key(v));
        // a joining rule focused on a missing subject says no without asking its conditions
        assertEquals("heddle.rule.no_subject", key(reader.condition(json("{\"type\":\"all\",\"subject\":\"ore\",\"conditions\":[]}")).getOrThrow().test(ctx)));
        // the rule's own reason wins
        final Verdict own = reader.condition(json("{\"type\":\"pack:spy_condition\",\"subject\":\"parent_a\",\"reason\":\"mypack.no_parent\"}")).getOrThrow().test(ctx);
        assertEquals("mypack.no_parent", key(own));
        // a quantity: 0, though the type would answer 7
        assertEquals(0.0, reader.quantity(json("{\"type\":\"pack:spy_quantity\",\"subject\":\"gas_a\"}")).getOrThrow().value(ctx));
        assertEquals(7.0, reader.quantity(json("{\"type\":\"pack:spy_quantity\"}")).getOrThrow().value(ctx), "control: unfocused it answers");
        // an outcome: does not run
        reader.outcome(json("{\"type\":\"pack:spy_outcome\",\"subject\":\"offspring\"}")).getOrThrow().apply(ctx, Outputs.none());
        assertEquals(0, ran);
        reader.outcome(json("{\"type\":\"pack:spy_outcome\"}")).getOrThrow().apply(ctx, Outputs.none());
        assertEquals(1, ran, "control: unfocused it runs");
    }

    @Test
    void aContextWithoutSubjectsIsAsIn030() {
        final RuleContext ctx = TestContexts.builder().score(0.5).build();
        assertTrue(ctx.subjectNames().isEmpty());
        assertTrue(ctx.subject("a").isEmpty());
        assertTrue(ctx.focus("a").isEmpty());
        assertTrue(ctx.focus("a", Outputs.none()).isEmpty());
        assertTrue(ctx.entity().isEmpty());
        assertTrue(ctx.item().isEmpty());
        assertEquals(0.5, ctx.toBuilder().build().score().orElseThrow());
    }

    @Test
    void subjectNamesAreChecked() {
        assertTrue(Subject.isValidName("parent_a"));
        assertTrue(Subject.isValidName("gas_2"));
        assertFalse(Subject.isValidName("Parent"));
        assertFalse(Subject.isValidName(""));
        assertFalse(Subject.isValidName(null));
        assertFalse(Subject.isValidName("a:b"));
        assertFalse(Subject.isValidName("a".repeat(65)));
        assertThrows(IllegalArgumentException.class, () -> TestContexts.builder().noSubject("x").subject("Bad", null));
    }

    // ---------- named slots, as far as they go without a stack ----------

    @Test
    void outputsWithoutNamedSlots() {
        final Outputs o = Outputs.builder().build();
        assertSame(Outputs.none(), o);
        assertTrue(Outputs.none().names().isEmpty());
        assertSame(Outputs.none(), Outputs.none().focus("product"), "no slot: an empty view");
        assertTrue(Outputs.none().item("product").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> Outputs.none().setItem("product", null), "names never grow");
        assertThrows(IllegalArgumentException.class, () -> Outputs.none().setFluid("product", null));
        assertTrue(Outputs.ofItems(List.of()).names().isEmpty());
    }

    // ---------- the random source and chance ----------

    @Test
    void theSameSeedGivesTheSameDraws() {
        final RandomSource a = seeded(42L).random();
        final RandomSource b = seeded(42L).random();
        for (int i = 0; i < 5; i++) assertEquals(a.nextDouble(), b.nextDouble());
        assertNotEquals(seeded(42L).random().nextDouble(), seeded(43L).random().nextDouble());
    }

    @Test
    void aContextAndItsCopiesShareOneSource() {
        final RuleContext ctx = seeded(7L);
        assertSame(ctx.random(), ctx.toBuilder().build().random());
        final RandomSource own = RandomSource.create(1L);
        assertSame(own, TestContexts.builder().random(own).build().random(), "a given source is shared, not copied");
    }

    @Test
    void chanceAtZeroAndOne() {
        final Condition never = reader.condition(json("{\"type\":\"chance\",\"probability\":0}")).getOrThrow();
        final Condition always = reader.condition(json("{\"type\":\"chance\",\"probability\":1}")).getOrThrow();
        final Condition below = reader.condition(json("{\"type\":\"chance\",\"probability\":-3}")).getOrThrow();
        final Condition above = reader.condition(json("{\"type\":\"chance\",\"probability\":7}")).getOrThrow();
        final RuleContext ctx = seeded(1L);
        for (int i = 0; i < 50; i++) {
            assertFalse(never.test(ctx).passed());
            assertTrue(always.test(ctx).passed());
            assertFalse(below.test(ctx).passed());
            assertTrue(above.test(ctx).passed());
        }
        assertEquals("heddle.condition.chance", key(never.test(ctx)));
    }

    @Test
    void chanceBetweenFollowsTheSeededDraws() {
        final Condition half = reader.condition(json("{\"type\":\"chance\",\"probability\":0.5}")).getOrThrow();
        final RuleContext ctx = seeded(12345L);
        final RandomSource expected = new XoroshiroRandomSource(12345L);
        int yes = 0;
        for (int i = 0; i < 200; i++) {
            final boolean want = expected.nextDouble() < 0.5;
            assertEquals(want, half.test(ctx).passed(), "draw " + i);
            if (want) yes++;
        }
        assertTrue(yes > 60 && yes < 140, "about half: " + yes);
    }

    @Test
    void chanceAlwaysDrawsExactlyOnce() {
        // after a chance at 0 and one at 1, the next draw is the third number of the stream
        final RuleContext ctx = seeded(99L);
        reader.condition(json("{\"type\":\"chance\",\"probability\":0}")).getOrThrow().test(ctx);
        reader.condition(json("{\"type\":\"chance\",\"probability\":1}")).getOrThrow().test(ctx);
        final RandomSource expected = new XoroshiroRandomSource(99L);
        expected.nextDouble();
        expected.nextDouble();
        assertEquals(expected.nextDouble(), ctx.random().nextDouble());
    }

    @Test
    void theSameSeedGivesTheSameAnswersTwice() {
        final String rule = "{\"type\":\"all\",\"conditions\":[{\"type\":\"chance\",\"probability\":0.7},{\"type\":\"chance\",\"probability\":0.7},{\"type\":\"chance\",\"probability\":0.7}]}";
        final Condition c = reader.condition(json(rule)).getOrThrow();
        final List<Boolean> first = new ArrayList<>();
        final List<Boolean> second = new ArrayList<>();
        for (long seed = 0; seed < 30; seed++) first.add(c.test(seeded(seed)).passed());
        for (long seed = 0; seed < 30; seed++) second.add(c.test(seeded(seed)).passed());
        assertEquals(first, second);
        assertTrue(first.contains(true) && first.contains(false), "the control: both answers occur over 30 seeds");
    }

    @Test
    void chanceTakesAQuantityAndHoldsNaNAsZero() {
        final Condition fromScore = reader.condition(json("{\"type\":\"chance\",\"probability\":{\"type\":\"score\"}}")).getOrThrow();
        assertTrue(fromScore.test(TestContexts.builder().seed(3L).score(1.0).build()).passed());
        assertFalse(fromScore.test(TestContexts.builder().seed(3L).score(0.0).build()).passed());
        lookup.putSource(new TypeSource("script", Map.of(), Map.of(ResourceLocation.fromNamespaceAndPath("pack", "nan"),
                (QuantityType) (s, r) -> DataResult.success(new Builtins.Rule.Num(s, ctx -> Double.NaN))), Map.of()));
        final Condition nan = reader.condition(json("{\"type\":\"chance\",\"probability\":{\"type\":\"pack:nan\"}}")).getOrThrow();
        for (int i = 0; i < 20; i++) assertFalse(nan.test(seeded(i)).passed());
    }

    @Test
    void chanceRefusals() {
        assertTrue(error(reader.condition(json("{\"type\":\"chance\"}"))).contains("probability: missing"));
        assertTrue(error(reader.condition(json("{\"type\":\"chance\",\"probability\":{\"type\":\"clamp\"}}"))).contains("probability: heddle:clamp: value: missing"));
    }

    // ---------- if ----------

    @Test
    void ifRunsOneBranch() {
        final List<String> log = new ArrayList<>();
        final ResourceLocation then = ResourceLocation.fromNamespaceAndPath("pack", "then");
        final ResourceLocation otherwise = ResourceLocation.fromNamespaceAndPath("pack", "else");
        lookup.putSource(new TypeSource("script", Map.of(), Map.of(), Map.of(
                then, (OutcomeType) (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> log.add("then"))),
                otherwise, (OutcomeType) (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> log.add("else"))))));
        final String yes = "{\"type\":\"compare\",\"left\":1,\"op\":\"<\",\"right\":2}";
        final String no = "{\"type\":\"compare\",\"left\":3,\"op\":\"<\",\"right\":2}";
        final RuleContext ctx = TestContexts.empty();
        reader.outcome(json("{\"type\":\"if\",\"condition\":" + yes + ",\"then\":{\"type\":\"pack:then\"},\"else\":{\"type\":\"pack:else\"}}")).getOrThrow().apply(ctx, Outputs.none());
        reader.outcome(json("{\"type\":\"if\",\"condition\":" + no + ",\"then\":{\"type\":\"pack:then\"},\"else\":{\"type\":\"pack:else\"}}")).getOrThrow().apply(ctx, Outputs.none());
        reader.outcome(json("{\"type\":\"if\",\"condition\":" + no + ",\"then\":{\"type\":\"pack:then\"}}")).getOrThrow().apply(ctx, Outputs.none());
        // bare lists are sequences
        reader.outcome(json("{\"type\":\"if\",\"condition\":" + yes + ",\"then\":[{\"type\":\"pack:then\"},{\"type\":\"pack:then\"}]}")).getOrThrow().apply(ctx, Outputs.none());
        assertEquals(List.of("then", "else", "then", "then"), log);
    }

    @Test
    void ifWithASeededChanceIsRepeatable() {
        final String rule = "{\"type\":\"if\",\"condition\":{\"type\":\"chance\",\"probability\":0.5},\"then\":{\"type\":\"pack:spy_outcome\"}}";
        final Outcome o = reader.outcome(json(rule)).getOrThrow();
        for (long seed = 0; seed < 40; seed++) o.apply(seeded(seed), Outputs.none());
        final int first = ran;
        ran = 0;
        for (long seed = 0; seed < 40; seed++) o.apply(seeded(seed), Outputs.none());
        assertEquals(first, ran);
        assertTrue(first > 5 && first < 35, "both branches over 40 seeds: " + first);
    }

    @Test
    void ifRefusals() {
        assertTrue(error(reader.outcome(json("{\"type\":\"if\",\"then\":[]}"))).contains("condition: missing"));
        assertTrue(error(reader.outcome(json("{\"type\":\"if\",\"condition\":{\"type\":\"all\",\"conditions\":[]}}"))).contains("then: missing"));
        final String m = error(reader.outcome(json("{\"type\":\"if\",\"condition\":{\"type\":\"all\",\"conditions\":[]},\"then\":[{\"type\":\"pack:spy_outcome\"},{\"type\":\"sequence\"}]}")));
        assertTrue(m.contains("then: heddle:sequence: outcomes[1]: heddle:sequence: outcomes: missing"), m);
        assertTrue(error(reader.outcome(json("{\"type\":\"if\",\"condition\":{\"type\":\"all\",\"conditions\":[]},\"then\":[],\"else\":5}"))).startsWith("heddle:if: else:"));
    }

    @Test
    void anIfFocusedOnAMissingSubjectDoesNothing() {
        final String rule = "{\"type\":\"if\",\"subject\":\"offspring\",\"condition\":{\"type\":\"all\",\"conditions\":[]},\"then\":{\"type\":\"pack:spy_outcome\"}}";
        reader.outcome(json(rule)).getOrThrow().apply(TestContexts.empty(), Outputs.none());
        assertEquals(0, ran);
    }
}
