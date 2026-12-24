package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.record.Rec;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Whether a stint begins at all (0.21.0): not when every step open from its start refuses. */
class BeginsTest {

    @Test
    void aRefusedFirstStepBeginsNoStint() {
        assertEquals(Optional.of("no staff"), Begins.refusal(List.of(Optional.of("no staff"))));
    }

    @Test
    void oneStepThatBeginsIsEnough() {
        assertEquals(Optional.empty(), Begins.refusal(List.of(Optional.of("no spike"), Optional.empty())));
        assertEquals(Optional.empty(), Begins.refusal(List.of(Optional.empty(), Optional.of("no spike"))));
        assertEquals(Optional.of("no staff"), Begins.refusal(List.of(Optional.of("no spike"), Optional.of("no staff"))), "the last reason is the one read");
    }

    @Test
    void askingNoStepRefusesNothing() {
        assertEquals(Optional.empty(), Begins.refusal(List.of()));
    }

    @Test
    void aRecordIsUntouchedUntilAStepBeginsOrEnds() {
        final BlockPos at = new BlockPos(0, 64, 0);
        final Target t = new Target(TargetIdentity.of(ResourceLocation.parse("heddle:block"), ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")),
                new TargetId.AtBlock(at)), List.of(at));
        final Rec r = new Rec(t, ResourceLocation.parse("mypack:table"), 0L);
        for (final String id : List.of("a", "b")) r.steps.add(new Rec.Step(id, ResourceLocation.parse("test:plain")));
        assertTrue(Begins.untouched(r));
        r.steps.get(1).data = new CompoundTag();
        assertFalse(Begins.untouched(r), "a step has begun");
        r.steps.get(1).data = null;
        r.steps.get(0).state = StepState.SKIPPED;
        assertFalse(Begins.untouched(r), "a step was passed over");
    }
}
