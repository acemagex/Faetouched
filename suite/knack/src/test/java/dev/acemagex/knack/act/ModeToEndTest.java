package dev.acemagex.knack.act;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * B-157: a fresh tool does not join a running mode, and a right-click with it ends the mode (the author's answer of
 * 2026-12-12). Which mode a right-click from another tool may end: the server's half (Activation.modeToEnd); the client
 * sends that mode's note from such a tool.
 */
class ModeToEndTest {

    private static final ResourceLocation MOMENTUM = ResourceLocation.parse("faetouched:momentum");
    private static final ResourceLocation SURGE = ResourceLocation.parse("faetouched:surge");
    private static final ResourceLocation A_MODE = ResourceLocation.parse("faetouched:a_mode");
    private static final List<ResourceLocation> PICKAXE = List.of(MOMENTUM, SURGE, A_MODE);
    private static final long MODE_NOTE = Activation.noteFor("active", A_MODE);

    @Test
    void aFreshToolEndsTheRunningMode() {
        assertEquals(Optional.of(A_MODE), Activation.modeToEnd(PICKAXE, "active", Optional.empty(), false, MODE_NOTE, Set.of(A_MODE)::contains));
    }

    @Test
    void aToolOnAKnackNeverActivatedEndsItToo() {
        // Momentum is never activated, so its tool's right-click is free to end the mode
        assertEquals(Optional.of(A_MODE), Activation.modeToEnd(PICKAXE, "active", Optional.of(MOMENTUM), false, MODE_NOTE, Set.of(A_MODE)::contains));
    }

    @Test
    void aToolOnAnActivatedKnackKeepsTheClickForItself() {
        // the control for the two above: Surge is activated, so its right-click is Surge's, and the mode stays
        assertEquals(Optional.empty(), Activation.modeToEnd(PICKAXE, "active", Optional.of(SURGE), true, MODE_NOTE, Set.of(A_MODE)::contains));
    }

    @Test
    void nothingRunningEndsNothing() {
        assertEquals(Optional.empty(), Activation.modeToEnd(PICKAXE, "active", Optional.empty(), false, MODE_NOTE, k -> false));
    }

    @Test
    void aNoteForAnotherKnackOrSlotEndsNothing() {
        assertEquals(Optional.empty(), Activation.modeToEnd(PICKAXE, "active", Optional.empty(), false, Activation.noteFor("active", SURGE), Set.of(A_MODE)::contains));
        assertEquals(Optional.empty(), Activation.modeToEnd(PICKAXE, "active", Optional.empty(), false, Activation.noteFor("other", A_MODE), Set.of(A_MODE)::contains));
    }

    @Test
    void aSlotThatCannotCarryTheModeEndsNothing() {
        assertEquals(Optional.empty(), Activation.modeToEnd(List.of(MOMENTUM, SURGE), "active", Optional.empty(), false, MODE_NOTE, Set.of(A_MODE)::contains));
    }

    @Test
    void theClientFindsTheModeEvenWithABurstRunningBesideIt() {
        // the review of b46837fe: Surge (a burst, no claim) can run beside a mode; the click must still end the mode
        final Set<ResourceLocation> modes = Set.of(A_MODE);
        assertEquals(Optional.of(A_MODE), Activation.modeElsewhere(PICKAXE, Optional.empty(), modes::contains));
        // the control: what 0.3.1's naming rule picks, the first running activated knack, is Surge
        assertEquals(Optional.of(SURGE), Activation.runningElsewhere(PICKAXE, Optional.empty(), Set.of(SURGE, A_MODE)::contains));
        assertEquals(Optional.empty(), Activation.modeElsewhere(PICKAXE, Optional.of(A_MODE), modes::contains), "never from the tool carrying it");
    }

    @Test
    void theToolCarryingTheModeIsNotThisPath() {
        // its own right-click goes through the ordinary activation (and toggles it off there)
        assertEquals(Optional.empty(), Activation.modeToEnd(PICKAXE, "active", Optional.of(A_MODE), false, MODE_NOTE, Set.of(A_MODE)::contains));
    }
}
