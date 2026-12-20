package dev.acemagex.knack.behaviour.speed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The guarded fall's arithmetic and the modifiers' names (behaviours-plan-0.2.md, section 2). */
class SpeedGuardTest {

    private static SpeedGuard.Applied a(final double applied, final double allowed) {
        return new SpeedGuard.Applied(applied, allowed);
    }

    @Test
    void aFallDividesExactlyToWhatTheClientAllows() {
        assertEquals(2.0 / 2.5, SpeedGuard.factor(List.of(a(2.5, 2.0))), 1e-12, "a ramp's step down from 2.5 to 2");
        assertEquals(1.0 / 8.0, SpeedGuard.factor(List.of(a(8, 1))), 1e-12, "a burst's end: the modifier divided out");
        assertEquals(8 * (1.0 / 8.0), 1.0, 1e-12);
    }

    @Test
    void neverAboveOne_soARiseWaitsForTheServer() {
        assertEquals(1, SpeedGuard.factor(List.of(a(1.5, 2.5))), "allowed above applied: the client waits for the modifier");
        assertEquals(1, SpeedGuard.factor(List.of()));
        for (double applied = 1; applied <= 64; applied *= 1.7) {
            for (double allowed = 0; allowed <= 70; allowed += 3.3) {
                final double f = SpeedGuard.factor(List.of(a(applied, allowed)));
                assertTrue(f <= 1 && f > 0, "factor " + f + " for applied " + applied + ", allowed " + allowed);
                assertTrue(applied * f <= Math.max(1, allowed) + 1e-9, "the client is never above what it allows");
            }
        }
    }

    @Test
    void twoModifiersEachDividedAlone() {
        // a ramp held at 2 (allowed 2) and a burst at 8 that the client has ended (allowed 1)
        assertEquals(1.0 / 8.0, SpeedGuard.factor(List.of(a(2, 2), a(8, 1))), 1e-12);
        assertEquals((1.5 / 2.0) * (1.0 / 8.0), SpeedGuard.factor(List.of(a(2, 1.5), a(8, 1))), 1e-12);
    }

    @Test
    void nonsenseIsLeftAlone() {
        assertEquals(1, SpeedGuard.factor(List.of(a(0, 1), a(Double.NaN, 1), a(-2, 1))));
        assertEquals(1.0 / 4.0, SpeedGuard.factor(List.of(a(4, Double.NaN))), 1e-12, "an allowed value that is not a number is 1");
        assertEquals(1.0 / 4.0, SpeedGuard.factor(List.of(a(4, 0.2))), 1e-12, "allowed below 1 is 1: the guard never slows below the game");
    }

    @Test
    void theServerKeepsALeftModifierForTheMargin() {
        assertTrue(SpeedGuard.holdsAfterLeaving(100, 100), "the tick it left");
        assertTrue(SpeedGuard.holdsAfterLeaving(100, 109));
        assertFalse(SpeedGuard.holdsAfterLeaving(100, 110), "gone once Knack's 10-tick margin is over");
        assertFalse(SpeedGuard.holdsAfterLeaving(100, 50), "a clock that went back (another world) holds nothing");
    }

    @Test
    void whatAClientAllows() {
        assertEquals(2.5, SpeedGuard.allowed(true, true, 2.5));
        assertEquals(1, SpeedGuard.allowed(false, true, 2.5), "outside survival: nothing, before the server's modifier goes");
        assertEquals(1, SpeedGuard.allowed(true, false, 8), "a knack the held stack does not carry");
        assertEquals(1, SpeedGuard.allowed(true, true, 0.5));
    }

    @Test
    void modifierIdsRoundTrip() {
        final ResourceLocation knack = ResourceLocation.parse("mypack:tools/momentum");
        final ResourceLocation id = SpeedGuard.modifierId(knack);
        assertEquals("knack:speed/mypack/tools/momentum", id.toString());
        assertEquals(Optional.of(knack), SpeedGuard.knackOf(id));
        assertEquals(Optional.empty(), SpeedGuard.knackOf(ResourceLocation.parse("knack:other/mypack/x")));
        assertEquals(Optional.empty(), SpeedGuard.knackOf(ResourceLocation.parse("minecraft:speed/mypack/x")));
        assertEquals(Optional.empty(), SpeedGuard.knackOf(ResourceLocation.parse("knack:speed/mypack")));
        assertEquals(0, SpeedGuard.amount(0.5));
        assertEquals(1.5, SpeedGuard.amount(2.5), 1e-12);
    }
}
