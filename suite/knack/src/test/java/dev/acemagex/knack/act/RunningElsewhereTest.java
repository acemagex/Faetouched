package dev.acemagex.knack.act;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * B-138: which knack a right-click that activated nothing names. The author's case: a mode on, its pickaxe
 * deleted, a fresh pickaxe right-clicked; before 0.3.1 nothing at all happened.
 */
class RunningElsewhereTest {

    private static final ResourceLocation MOMENTUM = ResourceLocation.parse("faetouched:momentum");
    private static final ResourceLocation SURGE = ResourceLocation.parse("faetouched:surge");
    private static final ResourceLocation A_MODE = ResourceLocation.parse("faetouched:a_mode");
    private static final List<ResourceLocation> PICKAXE = List.of(MOMENTUM, SURGE, A_MODE);

    @Test
    void aFreshToolNamesTheRunningMode() {
        assertEquals(Optional.of(A_MODE), Activation.runningElsewhere(PICKAXE, Optional.empty(), Set.of(A_MODE)::contains));
    }

    @Test
    void aToolCarryingAnotherKnackNamesItToo() {
        assertEquals(Optional.of(A_MODE), Activation.runningElsewhere(PICKAXE, Optional.of(MOMENTUM), Set.of(A_MODE)::contains));
    }

    @Test
    void theToolCarryingTheRunningKnackNamesNothing() {
        // its own right-click reaches the knack; no hint
        assertEquals(Optional.empty(), Activation.runningElsewhere(PICKAXE, Optional.of(A_MODE), Set.of(A_MODE)::contains));
    }

    @Test
    void nothingRunningNamesNothing() {
        assertEquals(Optional.empty(), Activation.runningElsewhere(PICKAXE, Optional.empty(), k -> false));
    }

    @Test
    void aKnackTheSlotCannotCarryIsNotNamed() {
        assertEquals(Optional.empty(), Activation.runningElsewhere(List.of(MOMENTUM, SURGE), Optional.empty(), Set.of(A_MODE)::contains));
    }
}
