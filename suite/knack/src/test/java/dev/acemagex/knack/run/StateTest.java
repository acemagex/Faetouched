package dev.acemagex.knack.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.ActivityView;
import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackRuns;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** knack:state's saved form, the margin's rules, the speed window on each side, and the end reasons (StateTest,
 *  MarginTest and EndReasonTest of the sketch). */
class StateTest {

    private static final ResourceLocation K = ResourceLocation.parse("mypack:momentum");
    private static final int M = KnackRuns.MARGIN_TICKS;

    private static CompoundTag step(final double s) {
        final CompoundTag t = new CompoundTag();
        t.putDouble("step", s);
        return t;
    }

    @Test
    void theSavedForm() {
        final KnackState s = KnackState.EMPTY.withCooldown(K, 600).rise(K, 0, t -> step(2));
        final JsonElement saved = KnackState.CODEC.encodeStart(JsonOps.INSTANCE, s).getOrThrow();
        assertEquals(TestEnv.json("{ \"knacks\": { \"mypack:momentum\": { \"cooldown_until\": 600, \"data\": { \"step\": 2.0 } } } }"), saved);
        // Heddle saves it as NBT, which keeps number types (JSON would read 2.0 back as a byte)
        final net.minecraft.nbt.Tag nbt = KnackState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, s).getOrThrow();
        assertEquals(s, KnackState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow());
        // an entry with none of the three is dropped
        assertTrue(KnackState.EMPTY.withCooldown(K, 0).knacks().isEmpty());
        assertTrue(s.withCooldown(K, 0).clearData().knacks().isEmpty());
    }

    @Test
    void heldIsSavedAndReadBack() {
        final KnackState s = KnackState.EMPTY.rise(K, 0, t -> step(2.5)).fall(K, 100, t -> step(1));
        final net.minecraft.nbt.Tag nbt = KnackState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, s).getOrThrow();
        final KnackState back = KnackState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, nbt).getOrThrow();
        assertEquals(s, back);
        assertEquals(100 + M, back.entry(K).held().orElseThrow().until());
        assertEquals(2.5, back.entry(K).serverData(100).getDouble("step"));
    }

    @Test
    void aFallThatChangesNothingOpensNoMargin() {
        final KnackState s = KnackState.EMPTY.rise(K, 0, t -> step(2));
        assertEquals(s, s.fall(K, 100, t -> step(2)));
        final KnackState real = s.fall(K, 100, t -> step(2)).fall(K, 105, t -> step(1));
        assertEquals(105 + M, real.entry(K).held().orElseThrow().until(), "a real fall after a no-op gets its whole margin");
        assertFalse(RunningImpl.sends(s, s.fall(K, 100, t -> step(2)), K, 100), "and nothing is sent for the no-op");
        final KnackState down = s.fall(K, 100, t -> step(1));
        assertTrue(RunningImpl.sends(s, down, K, 100));
        assertFalse(RunningImpl.sends(down, down.fall(K, 103, t -> step(1)), K, 103), "inside a margin, an unchanged client value is not resent");
        assertTrue(RunningImpl.sends(down, down.fall(K, 103, t -> step(0.5)), K, 103));
    }

    @Test
    void theStateNeverHandsOutItsTags() {
        KnackState.Entry.EMPTY.data().putInt("x", 1);
        assertTrue(KnackState.Entry.EMPTY.data().isEmpty(), "the shared empty entry's tag is never changed through data()");
    }

    @Test
    void theEndReasonsNamesAreFrozen() {
        assertEquals(List.of("ACTIVATED_AGAIN", "RAN_OUT", "DEATH", "RELOAD", "GAME_MODE", "OUTRANKED", "STOPPED", "GONE"),
                java.util.Arrays.stream(KnackEndReason.values()).map(Enum::name).toList(), "scripts see these names");
        assertEquals(KnackEndReason.GONE, EndReasons.of(EndReason.KIND_GONE, Optional.empty(), () -> { }));
    }

    @Test
    void aFallReachesTheClientFirst() {
        final KnackState up = KnackState.EMPTY.rise(K, 100, t -> step(2.5));
        final KnackState down = up.fall(K, 100, t -> step(1));
        final KnackState.Entry e = down.entry(K);
        assertEquals(1, e.data().getDouble("step"), "the client's value falls at once");
        assertEquals(2.5, e.serverData(100).getDouble("step"), "the server keeps the old one");
        assertEquals(2.5, e.serverData(100 + M - 1).getDouble("step"));
        assertEquals(1, e.serverData(100 + M).getDouble("step"), "and falls a margin later");
    }

    @Test
    void aFallInsideAnOpenMarginKeepsTheHeldValueAndItsEnd() {
        final KnackState down = KnackState.EMPTY.rise(K, 0, t -> step(2.5)).fall(K, 100, t -> step(2));
        final KnackState again = down.fall(K, 105, t -> step(1));
        assertEquals(1, again.entry(K).data().getDouble("step"));
        assertEquals(2.5, again.entry(K).serverData(105).getDouble("step"));
        assertEquals(100 + M, again.entry(K).held().orElseThrow().until(), "the margin counts from the first fall");
    }

    @Test
    void aRiseInsideAMarginEndsIt() {
        final KnackState down = KnackState.EMPTY.rise(K, 0, t -> step(2.5)).fall(K, 100, t -> step(1));
        final KnackState up = down.rise(K, 103, t -> step(3));
        assertTrue(up.entry(K).held().isEmpty());
        assertEquals(3, up.entry(K).serverData(103).getDouble("step"));
        assertEquals(3, up.entry(K).data().getDouble("step"));
    }

    @Test
    void aReloadFallsEveryKnacksDataAndKeepsCooldowns() {
        final KnackState s = KnackState.EMPTY.withCooldown(K, 900).rise(K, 0, t -> step(2));
        final KnackState r = s.fallAll(50);
        assertTrue(r.entry(K).data().isEmpty());
        assertEquals(2, r.entry(K).serverData(50).getDouble("step"));
        assertEquals(900, r.entry(K).cooldownUntil());
        final KnackState d = s.clearData();
        assertFalse(d.holdsData());
        assertEquals(900, d.entry(K).cooldownUntil());
    }

    @Test
    void theSpeedWindowOnEachSide() {
        final Optional<ActivityView> run = Optional.of(new ActivityView(Kinds.RUN, K.toString(), false, 0, OptionalLong.of(40 + M), Optional.empty()));
        assertEquals(40 + M, RunningImpl.speedsUntil(LogicalSide.SERVER, run, 0, null), "the server holds to the run's own end");
        assertEquals(40, RunningImpl.speedsUntil(LogicalSide.CLIENT, run, 0, null), "the client stops at the stated end");
        final Optional<ActivityView> mode = Optional.of(new ActivityView(Kinds.MODE, K.toString(), false, 0, OptionalLong.empty(), Optional.empty()));
        assertEquals(Long.MAX_VALUE, RunningImpl.speedsUntil(LogicalSide.CLIENT, mode, 0, null));
        final Optional<ActivityView> paused = Optional.of(new ActivityView(Kinds.MODE, K.toString(), true, 0, OptionalLong.empty(), Optional.empty()));
        assertEquals(0, RunningImpl.speedsUntil(LogicalSide.CLIENT, paused, 5, 15L), "a paused run speeds nothing on a client");
        assertEquals(15, RunningImpl.speedsUntil(LogicalSide.SERVER, paused, 5, 15L), "the server holds a pause for the margin");
        assertEquals(0, RunningImpl.speedsUntil(LogicalSide.SERVER, Optional.empty(), 15, 15L), "and no longer");
    }

    @Test
    void theEndReasons() {
        final AtomicInteger unexpected = new AtomicInteger();
        assertEquals(KnackEndReason.ACTIVATED_AGAIN, EndReasons.of(EndReason.OWNER, Optional.of(KnackEndReason.ACTIVATED_AGAIN), unexpected::incrementAndGet));
        assertEquals(KnackEndReason.STOPPED, EndReasons.of(EndReason.OWNER, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(KnackEndReason.RAN_OUT, EndReasons.of(EndReason.EXPIRED, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(KnackEndReason.DEATH, EndReasons.of(EndReason.DEATH, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(KnackEndReason.RELOAD, EndReasons.of(EndReason.RELOAD, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(KnackEndReason.GAME_MODE, EndReasons.of(EndReason.GAME_MODE, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(KnackEndReason.OUTRANKED, EndReasons.of(EndReason.OUTRANKED, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(0, unexpected.get());
        assertEquals(KnackEndReason.STOPPED, EndReasons.of(EndReason.LOGOUT, Optional.empty(), unexpected::incrementAndGet));
        assertEquals(1, unexpected.get());
        assertFalse(EndReasons.holdsMargin(KnackEndReason.RAN_OUT));
        assertFalse(EndReasons.holdsMargin(KnackEndReason.DEATH));
        assertTrue(EndReasons.holdsMargin(KnackEndReason.ACTIVATED_AGAIN));
        assertTrue(EndReasons.holdsMargin(KnackEndReason.RELOAD));
    }
}
