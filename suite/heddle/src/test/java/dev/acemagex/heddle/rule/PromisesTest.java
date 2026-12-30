package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import java.lang.reflect.Field;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

/**
 * Promises in suite/heddle/docs/rules-writing.md and
 * suite/heddle/docs/rules-custom-types.md that no plain test held before the review round (B-114, S3): each test here fails on one of
 * the mutants the Fable reviewer's engine analyst ran (B-112-fable-analyst-heddle.md, finding 9: M1 to M4).
 */
class PromisesTest {

    private static final ResourceLocation SPY = ResourceLocation.fromNamespaceAndPath("pack", "spy_outcome");

    private TypeLookup lookup;
    private Reader reader;
    private int ran;

    @BeforeEach
    void setUp() {
        lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.registerJava(RuleKind.OUTCOME, SPY, (OutcomeType) (s, r) -> DataResult.success(new Builtins.Rule.Out(s, (ctx, out) -> ran++)));
        lookup.fixJava();
        reader = new Reader(lookup, null);
    }

    /** M1: "an unknown type ... with one log line" (suite/heddle/docs/rules-custom-types.md): reading a rule of an unknown type warns, once. */
    @Test
    void readingAnUnknownTypeWarns() {
        final ResourceLocation absent = ResourceLocation.fromNamespaceAndPath("absentmod", "x");
        reader.condition(JsonParser.parseString("{\"type\":\"absentmod:x\"}")).getOrThrow();
        assertFalse(lookup.warnUnknown(RuleKind.CONDITION, absent), "the read had already warned for this kind and ID in this generation");
        // "once" per kind and ID is warnUnknown's own promise, held by RulesTest
    }

    /** M2: chance "draws one number ... before the probability is evaluated" (rules-writing.md), even when the probability draws too. */
    @Test
    void chanceDrawsBeforeItsProbability() {
        final Condition c = reader.condition(JsonParser.parseString("{\"type\":\"chance\",\"probability\":{\"type\":\"random\"}}")).getOrThrow();
        boolean differs = false;
        for (long seed = 0; seed < 40; seed++) {
            final RandomSource expected = new XoroshiroRandomSource(seed);
            final double draw = expected.nextDouble();
            final double probability = expected.nextDouble();
            assertEquals(draw < probability, c.test(TestContexts.builder().seed(seed).build()).passed(), "seed " + seed);
            if ((draw < probability) != (probability < draw)) differs = true;
        }
        assertTrue(differs, "the control: the other order would answer differently for some seed");
    }

    /** M3: pick makes "one draw first (whatever the weights), then each weight in order" (rules-writing.md). */
    @Test
    void pickDrawsBeforeItsWeights() {
        final String rule = "{\"type\":\"pick\",\"options\":[{\"weight\":{\"type\":\"random\"},\"outcome\":{\"type\":\"pack:spy_outcome\"}},"
                + "{\"weight\":0.5,\"outcome\":[]}]}";
        final var pick = reader.outcome(JsonParser.parseString(rule)).getOrThrow();
        int wouldDiffer = 0;
        for (long seed = 0; seed < 40; seed++) {
            final RandomSource expected = new XoroshiroRandomSource(seed);
            final double draw = expected.nextDouble();
            final double weight = expected.nextDouble();
            final boolean first = chosenFirst(draw, weight);
            if (first != chosenFirst(weight, draw)) wouldDiffer++;
            ran = 0;
            pick.apply(TestContexts.builder().seed(seed).build(), Outputs.none());
            assertEquals(first ? 1 : 0, ran, "seed " + seed);
        }
        assertTrue(wouldDiffer > 0, "the control: the other order would choose differently for some seed");
    }

    /** Whether the first option (weight {@code w}) is chosen against a second of 0.5, as Builtins.pick scales and chooses. */
    private static boolean chosenFirst(final double draw, final double w) {
        final double largest = Math.max(w, 0.5);
        final double[] weights = {w / largest, 0.5 / largest};
        return Builtins.choose(draw, weights, weights[0] + weights[1]) == 0;
    }

    /** M4: "asked on the client, an outcome skips itself and logs once" (rules-custom-types.md). */
    @Test
    void anOutcomeOnAClientLevelSkipsItself() throws ReflectiveOperationException {
        final var spy = reader.outcome(JsonParser.parseString("{\"type\":\"pack:spy_outcome\"}")).getOrThrow();
        ran = 0;
        spy.apply(TestContexts.empty(), Outputs.none());
        assertEquals(1, ran, "the control: on a server level it runs");
        spy.apply(RuleContext.of(clientLevel()).build(), Outputs.none());
        assertEquals(1, ran, "on a client level it did not run");
    }

    /** A second empty test level, allocated as TestContexts' is, with its isClientSide field set. */
    static Level clientLevel() throws ReflectiveOperationException {
        final Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        final Unsafe unsafe = (Unsafe) f.get(null);
        final Level level = (Level) unsafe.allocateInstance(TestContexts.level().getClass());
        unsafe.putBoolean(level, unsafe.objectFieldOffset(Level.class.getDeclaredField("isClientSide")), true);
        assertTrue(level.isClientSide());
        return level;
    }
}
