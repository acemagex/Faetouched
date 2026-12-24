package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.record.Rec;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.17.0: what a step type tells of its state, read off a record's view: from a state in use, a stored one and none yet. */
class StepNumbersTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    private static SequenceFile sequence() {
        final String json = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" }, { \"id\": \"b\", \"type\": \"test:plain\" }, { \"id\": \"c\", \"type\": \"test:plain\" } ] }";
        return StintData.readAll(Map.of(), Map.<ResourceLocation, JsonElement>of(S, TestEnv.json(json)), TestEnv.ENV, x -> { }).sequence(S).orElseThrow();
    }

    private static CompoundTag stored(final int format, final int value) {
        final CompoundTag t = new CompoundTag();
        t.putInt("format", format);
        t.put("value", IntTag.valueOf(value));
        return t;
    }

    /** Three steps: the first with its state read, the second with one only stored, the third not begun. */
    private static Rec rec() {
        final BlockPos at = new BlockPos(0, 64, 0);
        final Rec r = new Rec(new Target(TargetIdentity.of(ResourceLocation.parse("heddle:block"),
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(at)), List.of(at)), ResourceLocation.parse("mypack:t"), 0L);
        r.sequence = S;
        for (final String id : List.of("a", "b", "c")) r.steps.add(new Rec.Step(id, TestEnv.PLAIN));
        r.steps.get(0).value = 7;
        r.steps.get(1).data = stored(1, 5);
        return r;
    }

    private static List<Map<String, Double>> told(final Rec r, final SequenceFile seq) {
        return Views.of(r, seq, Set.of(), List.of()).steps().stream().map(StepView::numbers).toList();
    }

    @Test
    void aStepTellsItsNumbersWhereverItsStateIs() {
        assertEquals(List.of(Map.of("told", 7.0), Map.of("told", 5.0), Map.of("told", 0.0)), told(rec(), sequence()));
    }

    @Test
    void aViewKeepsTheNumbersOfItsMoment() {
        final Rec r = rec();
        final List<StepView> before = Views.of(r, sequence(), Set.of(), List.of()).steps();
        r.steps.get(0).value = 9;
        r.steps.get(1).value = 6;
        assertEquals(Map.of("told", 7.0), before.get(0).numbers());
        assertEquals(Map.of("told", 5.0), before.get(1).numbers());
        assertEquals(Map.of("told", 9.0), told(r, sequence()).get(0), "a later view");
    }

    @Test
    void aStateThatCannotBeReadTellsNothing() {
        final Rec r = rec();
        r.steps.get(1).data = stored(99, 5);
        assertEquals(Map.of(), told(r, sequence()).get(1), "of a later version");
        assertEquals(List.of(Map.of(), Map.of(), Map.of()), told(r, null), "a sequence that no longer loads");
    }
}
