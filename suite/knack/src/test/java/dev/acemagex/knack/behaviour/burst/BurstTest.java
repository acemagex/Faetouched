package dev.acemagex.knack.behaviour.burst;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.ActivityView;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackRuns;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.data.KnackReader;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** knack:burst without a game: its settings, the multiplier by side, the HUD's shares and seconds, the client's sounds. */
class BurstTest {

    private static Burst.Settings read(final String json) {
        return Burst.read(TestEnv.json(json)).getOrThrow();
    }

    private static String refused(final String json) {
        return Burst.read(TestEnv.json(json)).error().map(e -> e.message()).orElse("(read)");
    }

    @Test
    void defaultsAreTheContractsStartingValues() {
        final Burst.Settings s = read("{}");
        assertEquals(8, s.multiplier());
        assertEquals(100, s.durationTicks(), "5 seconds");
        assertEquals(600, s.cooldownTicks(), "30 seconds");
    }

    @Test
    void everyRangeEdge() {
        assertTrue(refused("{ \"multiplier\": 1 }").contains("multiplier: above 1 to 64"));
        read("{ \"multiplier\": 64 }");
        assertTrue(refused("{ \"duration_ticks\": 0 }").contains("duration_ticks: from 1"));
        assertTrue(refused("{ \"cooldown_ticks\": -1 }").contains("cooldown_ticks: from 0"));
        read("{ \"cooldown_ticks\": 0 }");
        assertTrue(refused("{ \"cooldown_ticks\": 1.5 }").contains("a whole number"));
        final String m = refused("{ \"duration\": 5 }");
        assertTrue(m.contains("unknown setting \"duration\"") && m.contains("duration_ticks"), m);
    }

    @Test
    void theMultiplierFollowsThisSidesSpeedWindow() {
        final Burst.Settings s = read("{}");
        assertEquals(8, Burst.INSTANCE.multiplier(s, view(Optional.empty(), 0, 100, 150)), "speeding: the run's own end (server) or stated end (client)");
        assertEquals(1, Burst.INSTANCE.multiplier(s, view(Optional.empty(), 0, 150, 150)), "the window over");
    }

    @Test
    void theHudsSharesAndSeconds() {
        assertEquals(1, Burst.share(OptionalLong.of(100), 100));
        assertEquals(0.5, Burst.share(OptionalLong.of(50), 100), 1e-12);
        assertEquals(0, Burst.share(OptionalLong.empty(), 100));
        assertEquals(0, Burst.share(OptionalLong.of(0), 100));
        assertEquals(0, Burst.cooledShare(600, 600), "the cooldown's bar starts empty");
        assertEquals(0.5, Burst.cooledShare(300, 600), 1e-12);
        assertEquals(1, Burst.cooledShare(0, 600));
        assertEquals(1, Burst.cooledShare(5, 0));
        assertEquals(0, Burst.seconds(0));
        assertEquals(1, Burst.seconds(1), "1s lasts to the very end");
        assertEquals(1, Burst.seconds(20));
        assertEquals(2, Burst.seconds(21));
        assertEquals(30, Burst.seconds(600));
    }

    @Test
    void endPlaysOnlyAtTheStatedEndAndReadyWhenTheCooldownRunsOut() {
        final BurstWatch w = new BurstWatch();
        // the first look, mid-run (a login): nothing
        assertEquals(Set.of(), w.observe(run(1000, 1100, 1700)));
        assertEquals(Set.of(), w.observe(run(1050, 1100, 1700)));
        // the stated end with the run still there (inside Knack's margin): end
        assertEquals(Set.of(BurstWatch.Sound.END), w.observe(run(1100, 1100, 1700)));
        assertEquals(Set.of(), w.observe(run(1105, 1100, 1700)), "once");
        assertEquals(Set.of(), w.observe(none(1111, 1700)), "the run gone a margin later: nothing more");
        assertEquals(Set.of(BurstWatch.Sound.READY), w.observe(none(1700, 1700)));
        assertEquals(Set.of(), w.observe(none(1800, 1700)));
    }

    @Test
    void aRunEndedEarlyPlaysNoEndOnTheClient() {
        final BurstWatch w = new BurstWatch();
        w.observe(run(1000, 1100, 1700));
        assertEquals(Set.of(), w.observe(none(1020, 1700)), "stopped, died, reloaded: the server plays end");
    }

    @Test
    void theServerPlaysEndOnlyForAnEndBeforeTheStatedEnd() {
        final OptionalLong stated = OptionalLong.of(1100);
        assertTrue(Burst.serverPlaysEnd(KnackEndReason.STOPPED, stated, 1050));
        assertTrue(Burst.serverPlaysEnd(KnackEndReason.DEATH, stated, 1099));
        assertFalse(Burst.serverPlaysEnd(KnackEndReason.STOPPED, stated, 1100), "inside the margin: the client played it at the stated end");
        assertFalse(Burst.serverPlaysEnd(KnackEndReason.RELOAD, stated, 1105));
        assertFalse(Burst.serverPlaysEnd(KnackEndReason.RAN_OUT, stated, 1110), "running out: the client's");
        assertFalse(Burst.serverPlaysEnd(KnackEndReason.RAN_OUT, stated, 1000));
    }

    @Test
    void readyWaitsForTheRunsOwnEndWhenTheCooldownIsShorter() {
        // cooldown_ticks 0: the cooldown ends at the stated end (1100), the run a margin later (1110)
        final BurstWatch w = new BurstWatch();
        w.observe(run(1050, 1100, 1100));
        assertEquals(Set.of(BurstWatch.Sound.END), w.observe(run(1100, 1100, 1100)), "end at the stated end, not ready yet");
        assertEquals(Set.of(), w.observe(run(1105, 1100, 1100)), "a press would still be ignored inside the margin");
        assertEquals(Set.of(BurstWatch.Sound.READY), w.observe(none(1111, 1100)), "ready once the run is gone");
    }

    @Test
    void aPressInsideTheMarginIsPastTheStatedEnd() {
        assertFalse(Burst.pastStatedEnd(OptionalLong.of(1100), 1099));
        assertTrue(Burst.pastStatedEnd(OptionalLong.of(1100), 1100));
        assertFalse(Burst.pastStatedEnd(OptionalLong.empty(), 5000));
    }

    @Test
    void nothingAtTheFirstLookEvenAfterTheCooldown() {
        assertEquals(Set.of(), new BurstWatch().observe(none(5000, 1700)));
    }

    @Test
    void aKnackFileNamingTheBurstReads() {
        final KnackDefinition<?> d = KnackReader.read(ResourceLocation.parse("mypack:surge"), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:burst\","
                + " \"settings\": { \"multiplier\": 8 }, \"cost\": { \"when\": \"activation\", \"amount\": 10 },"
                + " \"sounds\": { \"start\": \"minecraft:block.beacon.power_select\", \"ready\": \"minecraft:block.note_block.bell\" },"
                + " \"cues\": { \"timer\": \"#FF8040\", \"cooldown\": \"#80FFFFFF\" } }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
        assertEquals(0x80FFFFFF, (int) d.cues().get("cooldown"));
        assertTrue(KnackReader.read(ResourceLocation.parse("mypack:bad"), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:burst\","
                + " \"cost\": { \"when\": \"block\", \"amount\": 1 } }"), TestEnv.env(LogicalSide.SERVER)).isError(), "no per-block cost: activation only");
    }

    // a run as the client sees it: Heddle's end is the stated end plus Knack's margin
    private static KnackView run(final long clock, final long statedEnd, final long cooldownUntil) {
        return view(Optional.of(activity(statedEnd + KnackRuns.MARGIN_TICKS)), cooldownUntil, clock, statedEnd);
    }

    private static KnackView none(final long clock, final long cooldownUntil) {
        return view(Optional.empty(), cooldownUntil, clock, 0);
    }

    private static KnackView view(final Optional<ActivityView> run, final long cooldownUntil, final long clock, final long speedsUntil) {
        return new KnackView(LogicalSide.CLIENT, run, cooldownUntil, clock, new CompoundTag(), speedsUntil);
    }

    private static ActivityView activity(final long endsAt) {
        return new ActivityView(ResourceLocation.parse("knack:run"), "mypack:surge", false, 0, OptionalLong.of(endsAt), Optional.empty());
    }
}
