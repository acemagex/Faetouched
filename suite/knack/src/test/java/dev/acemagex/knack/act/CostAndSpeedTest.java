package dev.acemagex.knack.act;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.data.KnackReader;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameType;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** The cost and the composition as far as plain tests reach (CostFilterTest, StrikeCostTest and CompositionTest of the
 *  sketch): who is charged, and speeds composed in slot order. Activation with a
 *  real tool are module K's. */
class CostAndSpeedTest {

    private static KnackDefinition<?> knack(final String cost) {
        return KnackReader.read(ResourceLocation.parse("mypack:k"), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:test_flat\"" + cost + " }"),
                TestEnv.env(LogicalSide.SERVER)).getOrThrow();
    }

    @Test
    void whoIsCharged() {
        assertTrue(Activation.real(false, false), "a real player");
        assertFalse(Activation.real(false, true), "a stand-in without the test switch is never charged");
        assertTrue(Activation.real(true, true), "a stand-in under the test switch");
        assertTrue(Activation.counts(true, GameType.SURVIVAL));
        assertFalse(Activation.counts(false, GameType.SURVIVAL), "a stand-in without the test switch is never charged");
        assertFalse(Activation.counts(true, GameType.CREATIVE));
        assertFalse(Activation.counts(true, GameType.ADVENTURE), "survival exactly");
        assertTrue(Activation.costedPerBlock(knack(", \"cost\": { \"when\": \"block\", \"amount\": 1 }")));
        assertFalse(Activation.costedPerBlock(knack(", \"cost\": { \"when\": \"activation\", \"amount\": 1 }")), "a cost that is not per block is skipped");
        assertFalse(Activation.costedPerBlock(knack("")));
    }

    @Test
    void aCostIsRoundedAndNeverBelowZero() {
        assertEquals(2, CostsImpl.rounded(1.5));
        assertEquals(1, CostsImpl.rounded(1.49));
        assertEquals(0, CostsImpl.rounded(-3));
        assertEquals(0, CostsImpl.rounded(Double.NaN));
        assertEquals(0, CostsImpl.rounded(Double.POSITIVE_INFINITY));
    }

    @Test
    void speedsComposeInSlotOrder() {
        final UnaryOperator<Float> times4 = s -> s * 4;
        final UnaryOperator<Float> plus1 = s -> s + 1;
        assertEquals(9f, Activation.fold(2f, List.of(times4, plus1)));
        assertEquals(12f, Activation.fold(2f, List.of(plus1, times4)), "the order is the slots'");
        assertEquals(8f, Activation.fold(2f, List.of(times4, s -> 0f)), "a 0 is ignored");
        assertEquals(2f, Activation.fold(2f, List.of(s -> Float.NaN)));
        assertEquals(1f, Activation.kept(1f, -2f));
    }
}
