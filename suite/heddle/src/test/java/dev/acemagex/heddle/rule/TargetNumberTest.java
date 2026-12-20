package dev.acemagex.heddle.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.heddle.TestContexts;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetView;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Heddle 0.9.0's {@code heddle:target_number} and the rule context's target (H1): with a target, without one, a name the
 * target lacks, the default, a focus keeping the target, and what it refuses at read time.
 */
class TargetNumberTest {

    private Reader reader;
    private static final TargetIdentity VEIN = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"),
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(new BlockPos(1, 2, 3)));

    @BeforeEach
    void setUp() {
        final TypeLookup lookup = new TypeLookup();
        Builtins.register(lookup);
        lookup.fixJava();
        reader = new Reader(lookup, null);
    }

    private double value(final String json, final RuleContext ctx) {
        return reader.quantity(JsonParser.parseString(json)).getOrThrow().value(ctx);
    }

    private static RuleContext withVein() {
        return TestContexts.builder().target(TargetView.of(VEIN, Map.of("size", 14.0, "richness", 63.0))).build();
    }

    @Test
    void readsTheTargetsNumber() {
        assertEquals(14.0, value("{\"type\":\"target_number\",\"name\":\"size\"}", withVein()));
        assertEquals(63.0, value("{\"type\":\"heddle:target_number\",\"name\":\"richness\",\"default\":5}", withVein()), "the full ID too, and the default unused");
    }

    @Test
    void withoutATargetOrTheNameItGivesTheDefault() {
        assertEquals(0.0, value("{\"type\":\"target_number\",\"name\":\"size\"}", TestContexts.empty()), "no target: 0");
        assertEquals(7.5, value("{\"type\":\"target_number\",\"name\":\"size\",\"default\":7.5}", TestContexts.empty()), "no target: the default");
        assertEquals(2.0, value("{\"type\":\"target_number\",\"name\":\"wood\",\"default\":2}", withVein()), "a name the target lacks: the default");
    }

    @Test
    void theSpikeCountOfTheContract() {
        // Stint's tier-2 count: clamp(round(size x 0.1), 2, 4). Heddle's product reads "factors" (the contract's example
        // writes "terms", which is sum's key: reported to the plan session, B-136)
        final String count = "{\"type\":\"clamp\",\"value\":{\"type\":\"round\",\"value\":{\"type\":\"product\",\"factors\":[{\"type\":\"target_number\",\"name\":\"size\"},0.1]}},\"min\":2,\"max\":4}";
        assertEquals(2.0, value(count, TestContexts.builder().target(TargetView.of(VEIN, Map.of("size", 8.0))).build()));
        assertEquals(3.0, value(count, TestContexts.builder().target(TargetView.of(VEIN, Map.of("size", 30.0))).build()));
        assertEquals(4.0, value(count, TestContexts.builder().target(TargetView.of(VEIN, Map.of("size", 64.0))).build()));
    }

    @Test
    void aCopyKeepsTheTarget() {
        // (a focus keeps it too, by RuleContext.focusedOn; an item subject would start the game's registries in a plain test)
        final RuleContext c = TestContexts.builder().target(TargetView.of(VEIN, Map.of("size", 9.0))).build();
        assertEquals(9.0, value("{\"type\":\"target_number\",\"name\":\"size\"}", c.toBuilder().build()), "a copy keeps it");
        assertTrue(c.toBuilder().target(null).build().target().isEmpty(), "and it can be cleared");
    }

    @Test
    void refusesABadNameOrDefault() {
        assertTrue(reader.quantity(JsonParser.parseString("{\"type\":\"target_number\"}")).error().isPresent(), "no name");
        assertTrue(reader.quantity(JsonParser.parseString("{\"type\":\"target_number\",\"name\":\"Size\"}")).error().isPresent(), "upper case");
        assertTrue(reader.quantity(JsonParser.parseString("{\"type\":\"target_number\",\"name\":\"size\",\"default\":\"x\"}")).error().isPresent(), "a default that is not a number");
    }
}
