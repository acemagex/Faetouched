package dev.acemagex.stint.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.net.MarkNote;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

/** A record's stored form (docs/architecture.md) and the mark's note, with no game. Item stacks and block states need registries, so inputs and expected blocks are the test world's (T3, U1). */
class RecTest {

    private static final ResourceKey<net.minecraft.world.level.Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld"));

    private static Rec blob() {
        final BlockPos a = new BlockPos(1, 2, 3);
        final BlockPos b = new BlockPos(2, 2, 3);
        final Target t = new Target(TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), OVERWORLD, new TargetId.AtBlock(a)), List.of(a, b));
        final Rec r = new Rec(t, ResourceLocation.parse("mypack:vein"), 1_000_000_123L);
        r.numbers.put("richness", 42.0);
        r.sequence = ResourceLocation.parse("mypack:seq");
        final Rec.Step mark = new Rec.Step("mark", ResourceLocation.parse("stint:mark"));
        mark.state = StepState.PASSED;
        mark.score = OptionalDouble.of(1);
        mark.reason = Optional.of(StepReason.PASSED);
        mark.opened = OptionalLong.of(1_000_000_123L);
        final CompoundTag data = new CompoundTag();
        data.putInt("format", 1);
        data.put("value", new CompoundTag());
        mark.data = data;
        final Rec.Step wait = new Rec.Step("wait", ResourceLocation.parse("stint:test_open"));
        wait.opened = OptionalLong.of(1_000_000_200L);
        wait.deadline = OptionalLong.of(5_000_000_000L);   // past an int: game times are longs
        r.steps.add(mark);
        r.steps.add(wait);
        final CompoundTag line = new CompoundTag();
        line.putString("step", "spikes");
        r.props.add(line);
        final CompoundTag live = new CompoundTag();
        live.putInt("format", 3);
        live.putInt("value", 7);
        r.live = live;
        return r;
    }

    @Test
    void aRecordRoundTripsWithItsGameTimes() {
        final Rec r = blob();
        final Rec back = Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE);
        assertEquals(r.target, back.target);
        assertEquals(r.file, back.file);
        assertEquals(r.begun, back.begun);
        assertEquals(r.numbers, back.numbers);
        assertEquals(r.sequence, back.sequence);
        assertEquals(2, back.steps.size());
        assertEquals(StepState.PASSED, back.steps.get(0).state);
        assertEquals(OptionalDouble.of(1), back.steps.get(0).score);
        assertEquals(Optional.of(StepReason.PASSED), back.steps.get(0).reason);
        assertTrue(back.steps.get(0).data != null, "a begun step keeps its state (its begun marker)");
        assertEquals(StepState.PENDING, back.steps.get(1).state);
        assertEquals(OptionalLong.of(5_000_000_000L), back.steps.get(1).deadline, "a deadline is a game time and survives a save whole");
        assertEquals(OptionalLong.of(1_000_000_200L), back.steps.get(1).opened);
        assertEquals(r.props, back.props);
        assertEquals(r.live, back.live);
    }

    @Test
    void aReleasedRecordKeepsOnlyItsTargetFileNumbersAndBegun() {
        final Rec r = blob();
        r.released = true;
        final CompoundTag t = r.save(NbtOps.INSTANCE);
        assertTrue(!t.contains("steps") && !t.contains("sequence") && !t.contains("props") && !t.contains("live"), t.toString());
        final Rec back = Rec.load(t, NbtOps.INSTANCE);
        assertTrue(back.released);
        assertEquals(r.numbers, back.numbers);
        assertEquals(r.target, back.target);
    }

    /** 0.25.0: how far a recording is played on it, and the stint's luck. */
    @Test
    void aReplayUnderWayIsKeptWithItsRecord() {
        final Rec r = blob();
        r.luck = -8_123_456_789_012L;
        r.draws = 3;
        r.steps.get(0).draws = 2;
        assertEquals(null, Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE).played);
        r.played = new Rec.Played(new UUID(1, 2), new UUID(3, 4), Rotation.CLOCKWISE_90, Map.of("mark", 0.625));
        r.played.next = 41;
        r.played.elapsed = 260;
        final Rec back = Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE);
        assertEquals(r.luck, back.luck);
        assertEquals(3, back.draws);
        assertEquals(2, back.steps.get(0).draws);
        assertEquals(new UUID(1, 2), back.played.recording);
        assertEquals(new UUID(3, 4), back.played.worker);
        assertEquals(Rotation.CLOCKWISE_90, back.played.turn);
        assertEquals(Map.of("mark", 0.625), back.played.scores);
        assertEquals(41, back.played.next);
        assertEquals(260, back.played.elapsed);
    }

    /** 0.25.0: never better than it was recorded. */
    @Test
    void aPlayedStepHasTheRecordedScore() {
        final Rec.Played p = new Rec.Played(new UUID(1, 2), new UUID(3, 4), Rotation.NONE, Map.of("carve", 0.625));
        assertEquals(0.625, p.score("carve", true, 1));
        assertEquals(0.625, p.score("carve", true, 0.25));
        // one that fails keeps what it earned, up to the recorded score
        assertEquals(0.25, p.score("carve", false, 0.25));
        assertEquals(0.625, p.score("carve", false, 1));
        // the recorded stint had none for it
        assertTrue(Double.isNaN(p.score("mark", true, 1)));
    }

    @Test
    void theSameLuckDrawsTheSame() {
        final Rec one = blob();
        final Rec two = blob();
        one.luck = 99;
        two.luck = 99;
        final double first = Luck.of(one, one.steps.get(0)).nextDouble();
        assertEquals(first, Luck.of(two, two.steps.get(0)).nextDouble());
        // each asking, each step and what is outside them have draws of their own
        assertNotEquals(first, Luck.of(one, one.steps.get(0)).nextDouble());
        assertNotEquals(first, Luck.of(one, one.steps.get(1)).nextDouble());
        assertNotEquals(first, Luck.of(one).nextDouble());
        two.luck = 100;
        two.steps.get(0).draws = 0;
        assertNotEquals(first, Luck.of(two, two.steps.get(0)).nextDouble());
    }

    @Test
    void propsOfANewerFormatAreRefused() {
        final CompoundTag t = blob().save(NbtOps.INSTANCE);
        t.putInt("props_format", 2);
        assertThrows(IllegalArgumentException.class, () -> Rec.load(t, NbtOps.INSTANCE));
    }

    @Test
    void theMarksNoteIsStableAndNeverZeroForARecord() {
        final TargetIdentity id = blob().identity();
        assertEquals(0L, MarkNote.of(Optional.empty()));
        assertEquals(MarkNote.of(Optional.of(id)), MarkNote.of(Optional.of(blob().identity())));
        assertNotEquals(0L, MarkNote.of(Optional.of(id)));
        final TargetIdentity other = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), OVERWORLD, new TargetId.AtBlock(new BlockPos(1, 2, 4)));
        assertNotEquals(MarkNote.of(Optional.of(id)), MarkNote.of(Optional.of(other)));
    }
}
