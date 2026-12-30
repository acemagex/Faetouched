package dev.acemagex.knack.behaviour.ramp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.knack.client.behaviour.shared.HudBar;
import dev.acemagex.knack.run.KnackState;
import dev.acemagex.knack.TestEnv;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.data.KnackReader;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.junit.jupiter.api.Test;

/** knack:ramp without a game: its settings, its step, a streak's grace and cap, the meter (suite/knack/docs/ramp.md). */
class RampTest {

    private static Ramp.Settings read(final String json) {
        return Ramp.read(TestEnv.json(json)).getOrThrow();
    }

    private static String refused(final String json) {
        return Ramp.read(TestEnv.json(json)).error().map(e -> e.message()).orElse("(read)");
    }

    @Test
    void defaultsAreTheContractsStartingValues() {
        final Ramp.Settings s = read("{}");
        assertEquals(2.5, s.max());
        assertEquals(120, s.rampTicks(), "6 seconds");
        assertEquals(20, s.graceTicks());
        assertEquals(0.25, s.step());
        assertEquals(2.0, s.wornMax(), "held at 2 while the cost would break the tool");
        assertEquals(0, s.blockBonus(), "no bonus unless the file names one");
        assertEquals(6, read("{ \"block_bonus_ticks\": 6 }").blockBonus());
        assertTrue(refused("{ \"block_bonus_ticks\": -1 }").contains("block_bonus_ticks: from 0"));
    }

    @Test
    void everyRangeEdge() {
        assertTrue(refused("{ \"max_multiplier\": 1 }").contains("max_multiplier: above 1 to 64"));
        read("{ \"max_multiplier\": 64, \"step\": 1 }");
        assertTrue(refused("{ \"max_multiplier\": 64.5 }").contains("max_multiplier"));
        assertTrue(refused("{ \"ramp_ticks\": 0 }").contains("ramp_ticks: from 1 to 72000"));
        assertTrue(refused("{ \"ramp_ticks\": 2.5 }").contains("ramp_ticks: a whole number"));
        assertTrue(refused("{ \"grace_ticks\": 6 }").contains("grace_ticks: from 7"), "the game's own pause between blocks is 6 ticks");
        read("{ \"grace_ticks\": 7 }");
        assertTrue(refused("{ \"step\": 0 }").contains("step: above 0"));
        assertTrue(refused("{ \"step\": 1.6 }").contains("step: above 0 to 1.5"), "a step above max - 1 never rises");
        read("{ \"step\": 1.5 }");
        assertTrue(refused("{ \"worn_max_multiplier\": 2.6 }").contains("worn_max_multiplier: from 1 to 2.5"));
        assertTrue(refused("{ \"worn_max_multiplier\": 0.5 }").contains("worn_max_multiplier"));
        assertEquals(1.5, read("{ \"max_multiplier\": 1.5, \"step\": 0.5 }").wornMax(), "worn defaults to the top when the top is below 2");
        // defaults that follow the top, so a file leaving them out is never refused for the defaults' sake
        final Ramp.Settings low = read("{ \"max_multiplier\": 1.1 }");
        assertEquals(0.1, low.step(), 1e-12, "step defaults to the whole rise when the top is below 1.25");
        assertEquals(1.1, low.wornMax(), 1e-12);
    }

    @Test
    void aStepAsTallAsTheWholeRiseIsTakenForEveryTop() {
        // docs/ramp.md allows "at most max_multiplier - 1", and 1.4 - 1 comes out a hair below 0.4
        final java.util.List<String> refused = new java.util.ArrayList<>();
        for (int tenths = 11; tenths <= 640; tenths++) {
            final String max = tenths / 10 + "." + tenths % 10;
            final String step = (tenths - 10) / 10 + "." + tenths % 10;
            final String json = "{ \"max_multiplier\": " + max + ", \"step\": " + step + ", \"worn_max_multiplier\": 1 }";
            if (Ramp.read(TestEnv.json(json)).error().isPresent()) refused.add(max);
        }
        assertEquals(java.util.List.of(), refused, "tops whose whole rise is refused as one step");
        assertTrue(refused("{ \"max_multiplier\": 1.4, \"step\": 0.41 }").contains("step: above 0 to"), "a step above the rise still is");
    }

    @Test
    void unknownKeysAndWrongTypesAreRefusedByName() {
        final String m = refused("{ \"max\": 3 }");
        assertTrue(m.contains("unknown setting \"max\"") && m.contains("max_multiplier") && m.contains("worn_max_multiplier"), m);
        assertTrue(refused("{ \"step\": \"big\" }").contains("step: a number"));
    }

    @Test
    void theStepRisesInWholeStepsToTheTop() {
        final Ramp.Settings s = read("{}");
        assertEquals(1, Ramp.stepAt(s, 0));
        assertEquals(1, Ramp.stepAt(s, -5));
        assertEquals(1, Ramp.stepAt(s, 19), "the first step (0.25 of 1.5 over 120 ticks) comes at tick 20");
        assertEquals(1.25, Ramp.stepAt(s, 20), 1e-12);
        assertEquals(1.75, Ramp.stepAt(s, 60), 1e-12);
        assertEquals(2.25, Ramp.stepAt(s, 119), 1e-12);
        assertEquals(2.5, Ramp.stepAt(s, 120), "the top at ramp_ticks");
        assertEquals(2.5, Ramp.stepAt(s, 100000));
        double last = 1;
        for (int t = 0; t <= 130; t++) {
            final double v = Ramp.stepAt(s, t);
            assertTrue(v >= last, "never falls while the streak runs");
            last = v;
        }
        // a top that is not a whole number of steps above 1 is still reached at ramp_ticks
        final Ramp.Settings odd = read("{ \"max_multiplier\": 2.3, \"step\": 0.5 }");
        assertEquals(2.0, Ramp.stepAt(odd, 119), 1e-12);
        assertEquals(2.3, Ramp.stepAt(odd, 120), 1e-12);
    }

    @Test
    void aStreakLapsesAfterExactlyTheGraceWindow() {
        final Ramp.Settings s = read("{}");
        final RampMining.Streak k = new RampMining.Streak();
        assertEquals(1, k.target(s), "no streak, no speed");
        assertFalse(k.lapsed(1000, 20));
        for (long t = 1000; t <= 1060; t++) k.mined(t);
        assertEquals(1.75, k.target(s), 1e-12, "60 ticks mined");
        assertFalse(k.lapsed(1080, 20), "20 ticks without mining: still inside the window");
        assertTrue(k.lapsed(1081, 20), "21: past it");
        k.reset();
        assertEquals(1, k.target(s));
        k.mined(2000);
        assertEquals(1, k.target(s), "a fresh streak starts from 1");
    }

    @Test
    void aBreakEndsTheBlock_soAnInstantBreakDoesNotMineForever() {
        // a block broken at once: START, then the break, and no STOP or ABORT from the client
        final RampMining.Streak k = new RampMining.Streak();
        k.destroying = true;
        k.mined(100);
        k.broke(100, null, 0);
        assertFalse(k.destroying(), "the break ends the block");
        assertTrue(k.running());
        assertTrue(k.lapsed(121, 20), "with nothing mined since, the streak lapses after the grace window");
    }

    @Test
    void theStreakCountsOnlyTheTicksSpentMining() {
        final Ramp.Settings s = read("{}");
        final RampMining.Streak k = new RampMining.Streak();
        final BlockPos at = new BlockPos(0, 0, 0);
        k.began(0, at);
        for (long t = 1; t <= 19; t++) k.mined(t);
        k.stopped(20, false); // let go, or looked away: that tick does not count
        assertEquals(1, k.target(s), 1e-12, "19 ticks mined");
        assertFalse(k.lapsed(40, 20), "held, not lost, through the grace window");
        assertEquals(1, k.target(s), 1e-12, "nothing builds while not mining, however long it stands");
        k.began(38, at);
        assertEquals(1.25, k.target(s), 1e-12, "the 20th tick of mining: the first step, though 38 ticks have gone by");
        k.began(38, at);
        k.mined(38);
        assertEquals(20, k.built, "one tick at most for each tick of the clock");
    }

    @Test
    void aFinishedBlockAddsItsBonus_andThePauseBeforeTheNextCounts() {
        final RampMining.Streak k = new RampMining.Streak();
        final BlockPos at = new BlockPos(0, 0, 0);
        final BlockPos other = new BlockPos(1, 0, 0);
        k.began(100, at);
        for (long t = 101; t <= 108; t++) k.mined(t);
        k.broke(108, other, 6);
        assertEquals(8, k.built, "another block broken meanwhile earns nothing");
        assertTrue(k.destroying(), "and does not end the one under way");
        k.stopped(109, true);
        k.broke(109, at, 6);
        assertEquals(15, k.built, "STOP's tick and the bonus");
        k.broke(109, at, 6);
        assertEquals(15, k.built, "one bonus for a block");
        k.began(115, other); // the game's pause: 109 to 115
        assertEquals(21, k.built, "the six ticks of the pause, the button held");
        k.broke(115, other, 0);
        k.began(130, at);
        assertEquals(22, k.built, "a longer gap is no pause: only the tick that begins the block");
        k.stopped(131, false);
        k.began(133, at);
        assertEquals(23, k.built, "nor is a gap after an unfinished block");
    }

    @Test
    void aStopWithNoBlockUnderWayKeepsNoGraceAlive() {
        // a tap on bedrock: its START is refused, so its ABORT must not count as mining
        final RampMining.Streak k = new RampMining.Streak();
        final BlockPos at = new BlockPos(0, 0, 0);
        k.began(100, at);
        k.stopped(101, false);
        k.stopped(115, false);
        k.stopped(119, true);
        assertTrue(k.lapsed(122, 20), "the grace runs from tick 101");
        assertEquals(0, k.built, "and nothing was mined");
    }

    @Test
    void anInstantBlockAfterInstantBlockBuildsATickEach() {
        final RampMining.Streak k = new RampMining.Streak();
        for (long t = 0; t < 10; t++) {
            final BlockPos at = new BlockPos((int) t, 0, 0);
            k.began(t, at);
            k.broke(t, at, 2);
        }
        assertEquals(9 + 20, k.built, "a tick each after the first, and each block's bonus");
    }

    @Test
    void aCappedStreakHoldsAtTheWornMultiplier() {
        final Ramp.Settings s = read("{}");
        final RampMining.Streak low = new RampMining.Streak();
        low.bonus(0, 60);
        low.cap(2);
        assertEquals(1.75, low.target(s), 1e-12, "below the cap, the step as it was");
        final RampMining.Streak k = new RampMining.Streak();
        k.bonus(0, 200);
        assertEquals(2.5, k.target(s));
        k.cap(2);
        assertEquals(2.0, k.target(s), "held at worn_max_multiplier");
        k.heldRemaining(2);
        k.heldRemaining(1);
        assertTrue(k.capped(), "the same tool, as worn or more: still capped (a cost asked now would read the capped step)");
        k.heldRemaining(3);
        assertFalse(k.capped(), "repaired, or a fresher tool held: the cap lifts");
        assertEquals(2.5, k.target(s));
        k.cap(2);
        k.reset();
        assertTrue(k.capped(), "a lapse keeps the cap: a new streak on the same worn tool stays at worn_max_multiplier");
        k.bonus(1000, 200);
        assertEquals(2.0, k.target(s));
        k.heldRemaining(5);
        assertFalse(k.capped(), "a repaired or fresher tool lifts it");
    }

    @Test
    void theMultiplierIsTheStepThisSideHolds() {
        final Ramp.Settings s = read("{}");
        assertEquals(1, Ramp.INSTANCE.multiplier(s, view(LogicalSide.SERVER, null)));
        assertEquals(2.25, Ramp.INSTANCE.multiplier(s, view(LogicalSide.CLIENT, 2.25)));
        assertEquals(2.5, Ramp.INSTANCE.multiplier(s, view(LogicalSide.SERVER, 9.0)), "never above the top");
        assertEquals(1, Ramp.INSTANCE.multiplier(s, view(LogicalSide.SERVER, 0.5)));
        assertTrue(RampMining.withRamp(new CompoundTag(), 1, 0).isEmpty());
        assertTrue(RampMining.withRamp(RampMining.withRamp(new CompoundTag(), 2.0, 9), 1, 0).isEmpty(), "a step of 1 and an empty bar are no data, so Knack drops the entry");
        final CompoundTag both = RampMining.withRamp(new CompoundTag(), 2.0, 9);
        assertEquals(2.0, both.getDouble(Ramp.STEP));
        assertEquals(9, both.getInt(Ramp.BAR));
    }

    @Test
    void theBarIsTheTicksMinedInTheHudsOwnPixels() {
        final Ramp.Settings s = new Ramp.Settings(2.5, 600, 20, 0.25, 2, 0);
        final RampMining.Streak k = new RampMining.Streak();
        assertEquals(0, k.bar(s), "no streak, no bar");
        k.mined(0);
        assertEquals(0, k.bar(s), "nothing built yet");
        int last = 0;
        int changes = 0;
        for (long t = 1; t <= 700; t++) {
            k.mined(t);
            final int bar = k.bar(s);
            final double line = Math.min(s.max(), 1 + t / 600.0 * (s.max() - 1));
            assertEquals(HudBar.filled((line - 1) / (s.max() - 1)), bar, "as the HUD would draw it, at tick " + t);
            assertTrue(bar >= last, "never back while mining, at tick " + t);
            if (bar != last) changes++;
            last = bar;
        }
        assertEquals(Ramp.BAR_PIXELS, last);
        assertEquals(Ramp.BAR_PIXELS, changes, "one write a pixel over a whole streak, at most");
        k.cap(5);
        assertEquals(HudBar.filled(1.0 / 1.5), k.bar(s), "a worn tool holds the bar at its step");
    }

    @Test
    void aBarChangeNeverHandsBackAFallingStep() {
        final ResourceLocation id = ResourceLocation.parse("mypack:momentum");
        KnackState state = apply(KnackState.EMPTY, id, 0, 2.0, 20);
        assertEquals(20, state.entry(id).data().getInt(Ramp.BAR));
        state = apply(state, id, 1, 2.0, 21);
        assertEquals(21, state.entry(id).data().getInt(Ramp.BAR), "a change of the bar beside an unchanged step is written");
        assertEquals(state.entry(id).data(), state.entry(id).serverData(1), "a bar change opens no margin");
        state = apply(state, id, 8, 1, 0); // the lapse
        assertTrue(state.entry(id).data().isEmpty(), "the client is empty at once");
        assertEquals(2.0, state.entry(id).serverData(9).getDouble(Ramp.STEP), "the server holds the step");
        state = apply(state, id, 12, 1, 3); // a new streak inside the margin
        assertEquals(3, state.entry(id).data().getInt(Ramp.BAR), "its bar reaches the client");
        assertFalse(state.entry(id).data().contains(Ramp.STEP), "without the old step");
        assertEquals(2.0, state.entry(id).serverData(8 + 9).getDouble(Ramp.STEP), "and the margin still counts from the fall");
        assertFalse(state.entry(id).serverData(8 + 10).contains(Ramp.STEP), "which it does not push out");
    }

    /** As RampMining writes: the server reads the held data through a fall's margin. */
    private static KnackState apply(final KnackState state, final ResourceLocation id, final long clock, final double step, final int bar) {
        final CompoundTag server = state.entry(id).serverData(clock);
        final double now = server.contains(Ramp.STEP) ? server.getDouble(Ramp.STEP) : 1;
        final RampMining.Write how = RampMining.how(step, bar, now, server.getInt(Ramp.BAR));
        if (how == RampMining.Write.RISE) return state.rise(id, clock, t -> RampMining.withRamp(t, step, bar));
        if (how == RampMining.Write.FALL) return state.fall(id, clock, t -> RampMining.withRamp(t, step, bar));
        return state;
    }

    @Test
    void aBlockUnderWayBuildsOnlyWhileThePlayerSwings() {
        final Ramp.Settings s = read("{ \"max_multiplier\": 2, \"ramp_ticks\": 40, \"grace_ticks\": 10 }");
        final RampMining.Streak k = new RampMining.Streak();
        k.began(0, new BlockPos(1, 2, 3));
        for (int t = 1; t <= 12; t++) k.under(t, true);
        assertEquals(1.25, k.target(s));
        // a screen opens: the client says nothing more, not even that it stopped
        for (int t = 13; t <= 22; t++) k.under(t, false);
        assertEquals(1.25, k.target(s), "held, not built");
        assertFalse(k.lapsed(22, 10));
        assertTrue(k.lapsed(23, 10), "and the grace runs from the last swing");
        k.lapse();
        assertEquals(1, k.target(s));
        assertTrue(k.destroying(), "the client never said it stopped");
        k.under(40, false);
        assertFalse(k.running());
        for (int t = 41; t <= 51; t++) k.under(t, true);
        assertEquals(1.25, k.target(s), "swings at the same block begin the next streak");
        k.stopped(52, false);
        k.under(53, true);
        assertEquals(1.25, k.target(s));
        k.lapse();
        k.under(54, true);
        assertFalse(k.running(), "a swing with no block under way is no mining");
    }

    @Test
    void aSwingIsToldFromTheAttacksStrength() {
        // a pickaxe, a hand, a tool ready again within a tick, and one that takes a minute
        for (final float delay : new float[] {20 / 1.2f, 5, 0.02f, 1200}) {
            assertTrue(swung(1, delay, false), "the tick of a swing, delay " + delay);
            assertTrue(swung(5, delay, false), "5 ticks on, delay " + delay);
            assertFalse(swung(6, delay, true), "6 ticks on, whatever the arm does, delay " + delay);
            assertFalse(swung(5000, delay, true), "long ago, delay " + delay);
        }
        assertTrue(swung(1, Float.POSITIVE_INFINITY, true), "an attack speed of 0: the arm tells");
        assertFalse(swung(1, Float.POSITIVE_INFINITY, false));
    }

    /** As the game answers for a count of ticks since the swing (Player.getAttackStrengthScale). */
    private static boolean swung(final int ticks, final float delay, final boolean arm) {
        return RampMining.swungLately(Math.max(0, Math.min(1, (ticks + RampMining.SWING_LOOK) / delay)), delay, arm);
    }

    @Test
    void aBlockBrokenAtOnceIsNeverUnderWay() {
        final BlockPos at = new BlockPos(1, 2, 3);
        final RampMining.Streak refused = new RampMining.Streak();
        refused.began(0, at, true);
        assertFalse(refused.destroying(), "the server may refuse the break, and nothing tells of that");
        for (int t = 1; t <= 9; t++) refused.under(t, true);
        assertEquals(0, refused.built, "swings at a mob or the air build nothing");
        assertTrue(refused.lapsed(21, 20));
        final RampMining.Streak broken = new RampMining.Streak();
        broken.began(0, at, true);
        broken.broke(0, at, 6);
        assertEquals(6, broken.built, "broken, it earns its bonus");
        broken.began(6, new BlockPos(1, 2, 4), true);
        assertEquals(12, broken.built, "and the pause to the next one counts");
    }

    @Test
    void anAbortAfterASilenceDoesNotRestartTheGrace() {
        final RampMining.Streak k = new RampMining.Streak();
        k.began(0, new BlockPos(1, 2, 3));
        k.under(1, true);
        k.under(15, false);
        k.stopped(16, false); // the screen closes, and only now does the client say it stopped
        assertFalse(k.lapsed(21, 20));
        assertTrue(k.lapsed(22, 20), "the grace runs from the last swing");
    }

    @Test
    void dataLeftWithNoStreakIsAStepOrABar() {
        assertFalse(RampMining.leftover(view(LogicalSide.SERVER, null)));
        assertTrue(RampMining.leftover(view(LogicalSide.SERVER, 2.0)));
        assertTrue(RampMining.leftover(viewOf(RampMining.withRamp(new CompoundTag(), 1, 5))));
    }

    @Test
    void aKnackFileNamingTheRampReads() {
        final KnackDefinition<?> d = KnackReader.read(ResourceLocation.parse("mypack:momentum"), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:ramp\","
                + " \"settings\": { \"max_multiplier\": 2.5 }, \"cost\": { \"when\": \"block\", \"amount\": 1 }, \"sounds\": { \"full\": \"minecraft:block.note_block.chime\" },"
                + " \"cues\": { \"meter\": \"#55AAFF\", \"meter_full\": \"#FFC020\" } }"), TestEnv.env(LogicalSide.SERVER)).getOrThrow();
        assertEquals(0xFF55AAFF, (int) d.cues().get("meter"));
        assertTrue(KnackReader.read(ResourceLocation.parse("mypack:bad"), TestEnv.json("{ \"format\": 1, \"behaviour\": \"knack:ramp\","
                + " \"cost\": { \"when\": \"activation\", \"amount\": 1 } }"), TestEnv.env(LogicalSide.SERVER)).isError(), "the ramp is never activated, so no activation cost");
    }

    private static CompoundTag stepTag(final double step) {
        final CompoundTag t = new CompoundTag();
        t.putDouble(Ramp.STEP, step);
        return t;
    }

    private static KnackView view(final LogicalSide side, final Double step) {
        return new KnackView(side, Optional.empty(), 0, 0, step == null ? new CompoundTag() : stepTag(step), 0);
    }

    private static KnackView viewOf(final CompoundTag data) {
        return new KnackView(LogicalSide.SERVER, Optional.empty(), 0, 0, data, 0);
    }
}
