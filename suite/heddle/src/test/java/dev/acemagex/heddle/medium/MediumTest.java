package dev.acemagex.heddle.medium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Emission;
import dev.acemagex.heddle.api.MediumEngine;
import dev.acemagex.heddle.api.MediumReading;
import dev.acemagex.heddle.script.ScriptMedium;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The medium service's promises, with no game: levels, cells and stacks are nulls, the offered amount is a field the
 * service reads through its injected amount function, and the thread check is a flag.
 */
class MediumTest {

    private static final ResourceLocation JAVA = ResourceLocation.fromNamespaceAndPath("effluvia", "cells");
    private static final ResourceLocation SCRIPT = ResourceLocation.fromNamespaceAndPath("pack", "gases");

    private int amount;
    private boolean onServerThread;
    private int copies;
    private MediumService medium;

    @BeforeEach
    void setUp() {
        amount = 300;
        onServerThread = true;
        copies = 0;
        medium = new MediumService(l -> onServerThread, s -> amount, s -> {
            copies++;
            return s;
        });
    }

    private Emission emit(final FluidAction action) {
        return medium.emit(null, null, null, action);
    }

    /** An engine that stores what it is told to, reads one fixed answer, and says it simulates. */
    private static MediumEngine engine(final int takes, final MediumReading reading, final boolean simulating) {
        return new MediumEngine() {
            @Override
            public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final FluidAction action) {
                return Emission.stored(takes);
            }

            @Override
            public MediumReading read(final ServerLevel level, final BlockPos cell) {
                return reading;
            }

            @Override
            public boolean simulating(final ServerLevel level, final BlockPos cell) {
                return simulating;
            }
        };
    }

    @Test
    void withNoEngineEverythingIsVentedNothingIsReadNothingSimulates() {
        assertEquals(Emission.ventedAll(300), emit(FluidAction.EXECUTE));
        assertEquals(Emission.ventedAll(300), emit(FluidAction.SIMULATE));
        assertSame(MediumReading.EMPTY, medium.read(null, null));
        assertFalse(medium.simulating(null, null));
        assertEquals(Optional.empty(), medium.engine());
    }

    @Test
    void anEmptyStackNeverReachesTheEngine() {
        medium.putScript(SCRIPT, engine(999, MediumReading.EMPTY, true));
        amount = 0;
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE));
        assertEquals(0, copies);
    }

    @Test
    void theEngineGetsACopyAndItsReplyComesBack() {
        final MediumReading reading = new MediumReading(List.of(), true);
        medium.putScript(SCRIPT, engine(250, reading, true));
        assertEquals(Emission.stored(250), emit(FluidAction.EXECUTE));
        assertEquals(1, copies);
        assertSame(reading, medium.read(null, null));
        assertTrue(medium.simulating(null, null));
        assertEquals(Optional.of(SCRIPT), medium.engine());
    }

    @Test
    void javaWinsOverScriptAndOnlyOneJavaEngineIsTaken() {
        medium.putScript(SCRIPT, engine(1, MediumReading.EMPTY, false));
        medium.registerJava(JAVA, engine(2, MediumReading.EMPTY, false));
        assertEquals(2, emit(FluidAction.EXECUTE).accepted());
        assertFalse(medium.putScript(SCRIPT, engine(3, MediumReading.EMPTY, false)), "a script engine is refused while Java answers");
        assertEquals(2, emit(FluidAction.EXECUTE).accepted());
        assertThrows(IllegalStateException.class, () -> medium.registerJava(JAVA, engine(4, MediumReading.EMPTY, false)));
    }

    @Test
    void noJavaEngineAfterRegistrationEnds() {
        medium.putScript(SCRIPT, engine(1, MediumReading.EMPTY, false));
        medium.fix();
        assertThrows(IllegalStateException.class, () -> medium.registerJava(JAVA, engine(2, MediumReading.EMPTY, false)));
        assertEquals(1, emit(FluidAction.EXECUTE).accepted(), "the script engine still answers");
    }

    @Test
    void aScriptEngineIsReplacedWholeAndCleared() {
        medium.putScript(SCRIPT, engine(1, MediumReading.EMPTY, false));
        medium.putScript(SCRIPT, engine(2, MediumReading.EMPTY, false));
        assertEquals(2, emit(FluidAction.EXECUTE).accepted());
        medium.clearScript();
        assertEquals(Emission.ventedAll(300), emit(FluidAction.EXECUTE));
    }

    @Test
    void anEngineFaultGivesTheStandIns() {
        final AtomicInteger calls = new AtomicInteger();
        medium.putScript(SCRIPT, new MediumEngine() {
            @Override
            public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final FluidAction action) {
                calls.incrementAndGet();
                throw new IllegalStateException("boom");
            }

            @Override
            public MediumReading read(final ServerLevel level, final BlockPos cell) {
                return null;
            }

            @Override
            public boolean simulating(final ServerLevel level, final BlockPos cell) {
                throw new IllegalStateException("boom");
            }
        });
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE), "a throw: the emitter keeps everything");
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE));
        assertEquals(2, calls.get());
        assertSame(MediumReading.EMPTY, medium.read(null, null));
        assertFalse(medium.simulating(null, null));
        medium.putScript(SCRIPT, engine(301, MediumReading.EMPTY, false));
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE), "more accepted than offered: out of bounds");
    }

    @Test
    void anEmissionRefusesVentedOutsideAccepted() {
        assertThrows(IllegalArgumentException.class, () -> new Emission(5, 6));
        assertThrows(IllegalArgumentException.class, () -> new Emission(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Emission(5, -1));
    }

    @Test
    void aCallOffTheServerThreadThrowsBeforeAnyEngineIsAsked() {
        final AtomicInteger calls = new AtomicInteger();
        medium.putScript(SCRIPT, new MediumEngine() {
            @Override
            public Emission emit(final ServerLevel level, final BlockPos cell, final FluidStack stack, final FluidAction action) {
                calls.incrementAndGet();
                return Emission.NONE;
            }

            @Override
            public MediumReading read(final ServerLevel level, final BlockPos cell) {
                calls.incrementAndGet();
                return MediumReading.EMPTY;
            }

            @Override
            public boolean simulating(final ServerLevel level, final BlockPos cell) {
                calls.incrementAndGet();
                return false;
            }
        });
        onServerThread = false;
        assertThrows(IllegalStateException.class, () -> emit(FluidAction.EXECUTE));
        assertThrows(IllegalStateException.class, () -> medium.read(null, null));
        assertThrows(IllegalStateException.class, () -> medium.simulating(null, null));
        assertEquals(0, calls.get());
    }

    // ---------- the script engine's answers ----------

    private MediumEngine script(final ScriptMedium.Builder b) {
        return b.engine(s -> amount);
    }

    private ScriptMedium.Builder builder() {
        return new ScriptMedium(ns -> false).engine("pack:gases");
    }

    @Test
    void aScriptEnginesAnswersBecomeHeddlesTypes() {
        final boolean[] simulated = new boolean[1];
        medium.putScript(SCRIPT, script(builder()
                .emit((l, p, s, simulate) -> {
                    simulated[0] = simulate;
                    return 250.0;
                })
                .read((l, p) -> List.of())
                .simulating((l, p) -> true)));
        assertEquals(Emission.stored(250), emit(FluidAction.SIMULATE));
        assertTrue(simulated[0]);
        assertSame(MediumReading.EMPTY, medium.read(null, null), "an empty list reads as nothing");
        assertTrue(medium.simulating(null, null));
    }

    @Test
    void aScriptEnginesWrongAnswersAreFaults() {
        medium.putScript(SCRIPT, script(builder().emit((l, p, s, simulate) -> 2.5).read((l, p) -> "steam").simulating((l, p) -> 1)));
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE), "not a whole number");
        assertSame(MediumReading.EMPTY, medium.read(null, null), "not a stack");
        assertFalse(medium.simulating(null, null), "not a boolean");
        medium.putScript(SCRIPT, script(builder().emit((l, p, s, simulate) -> 400)));
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE), "more than offered");
        medium.putScript(SCRIPT, script(builder().emit((l, p, s, simulate) -> -1)));
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE), "negative");
    }

    @Test
    void aScriptEngineWithMissingFunctionsTakesNothingReadsNothing() {
        medium.putScript(SCRIPT, script(builder()));
        assertEquals(Emission.NONE, emit(FluidAction.EXECUTE));
        assertSame(MediumReading.EMPTY, medium.read(null, null));
        assertFalse(medium.simulating(null, null));
    }

    @Test
    void oneScriptEnginePerLoad() {
        final ScriptMedium load = new ScriptMedium(ns -> ns.equals("minecraft"));
        assertEquals(null, load.engine("minecraft:gases").id(), "a reserved namespace");
        final ScriptMedium.Builder first = load.engine("pack:a");
        final ScriptMedium.Builder second = load.engine("pack:b");
        assertSame(first, load.given());
        assertEquals(null, second.id());
    }
}
