package dev.acemagex.knack.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackSource;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The rule types' settings and the swap's cycle (OutcomesTest of the sketch; what they do in a world is module K). */
class RulesTest {

    private static final ResourceLocation A = ResourceLocation.parse("mypack:a");
    private static final ResourceLocation B = ResourceLocation.parse("mypack:b");
    private static final ResourceLocation C = ResourceLocation.parse("mypack:c");

    private static void refused(final DataResult<?> r, final String part) {
        assertTrue(r.error().isPresent(), "accepted");
        assertTrue(r.error().get().message().contains(part), r.error().get().message());
    }

    @Test
    void hasSettings() {
        final KnackRules.Has h = KnackRules.Has.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"slot\": \"active\", \"source\": \"conferred\" }")).getOrThrow();
        assertEquals(A, h.knack());
        assertEquals(Optional.of("active"), h.slot());
        assertEquals(Optional.of(KnackSource.CONFERRED), h.source());
        refused(KnackRules.Has.parse(TestEnv.json("{ }")), "knack: a knack ID");
        refused(KnackRules.Has.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"source\": \"bought\" }")), "source: innate, conferred or derived");
        refused(KnackRules.Has.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"slots\": 1 }")), "unknown key \"slots\"");
        // Heddle's reserved keys (subject, reason) are left to Heddle
        assertTrue(KnackRules.Has.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"subject\": \"tool\" }")).result().isPresent());
    }

    @Test
    void outcomeSettings() {
        final KnackRules.Grant g = KnackRules.Grant.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"fixed\": true }")).getOrThrow();
        assertTrue(g.fixed() && !g.replace() && g.slot().isEmpty());
        refused(KnackRules.Grant.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"slot\": \"Active\" }")), "slot: 1 to 32 of a-z, 0-9 and _");
        refused(KnackRules.Remove.parse(TestEnv.json("{ }")), "name a \"slot\" or a \"knack\"");
        refused(KnackRules.Remove.parse(TestEnv.json("{ \"slot\": \"active\", \"knack\": \"mypack:a\" }")), "name a \"slot\" or a \"knack\"");
        assertTrue(KnackRules.Remove.parse(TestEnv.json("{ \"knack\": \"mypack:a\", \"force\": true }")).getOrThrow().force());
        refused(KnackRules.Swap.parse(TestEnv.json("{ \"to\": \"next\" }")), "slot: required");
        refused(KnackRules.Swap.parse(TestEnv.json("{ \"slot\": \"active\", \"to\": \"sideways\" }")), "to: \"next\", \"previous\" or a knack ID");
        refused(KnackRules.optionalKnack(TestEnv.json("{ \"knak\": \"mypack:a\" }"), "knack:running"), "unknown key \"knak\"");
        assertEquals(Optional.of(A), KnackRules.optionalKnack(TestEnv.json("{ \"knack\": \"mypack:a\" }"), "knack:charge").getOrThrow());
    }

    @Test
    void theSwapCyclesWithNoEmptyStep() {
        final List<ResourceLocation> allowed = List.of(A, B, C);
        final KnackRules.Swap next = KnackRules.Swap.parse(TestEnv.json("{ \"slot\": \"active\" }")).getOrThrow();
        assertEquals(Optional.of(A), next.next(allowed, Optional.empty()), "an empty slot takes the first");
        assertEquals(Optional.of(B), next.next(allowed, Optional.of(A)));
        assertEquals(Optional.of(A), next.next(allowed, Optional.of(C)), "and wraps (A6: no empty step)");
        assertEquals(Optional.of(A), next.next(allowed, Optional.of(ResourceLocation.parse("mypack:gone"))), "a knack no longer allowed is replaced by the first");
        final KnackRules.Swap previous = KnackRules.Swap.parse(TestEnv.json("{ \"slot\": \"active\", \"to\": \"previous\" }")).getOrThrow();
        assertEquals(Optional.of(C), previous.next(allowed, Optional.of(A)));
        final KnackRules.Swap named = KnackRules.Swap.parse(TestEnv.json("{ \"slot\": \"active\", \"to\": \"mypack:b\" }")).getOrThrow();
        assertEquals(Optional.of(B), named.next(allowed, Optional.of(C)));
        assertTrue(named.next(List.of(A), Optional.empty()).isEmpty(), "a knack the slot does not allow is never swapped in");
        assertTrue(next.next(List.of(), Optional.empty()).isEmpty());
    }
}
