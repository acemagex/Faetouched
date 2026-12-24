package dev.acemagex.trellis.core.rules;

import static dev.acemagex.trellis.core.rules.Boards.t;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.GardenAct.Brush;
import dev.acemagex.trellis.core.rules.GardenAct.Plant;
import dev.acemagex.trellis.core.rules.GardenAct.Trowel;
import dev.acemagex.trellis.core.rules.GardenAct.Use;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The rules of a tick (the sketch's section 7). */
class TickTest {

    @Test
    void waterDrainsFasterWithEachWeedAround() {
        for (int weeds = 0; weeds <= 4; weeds++) {
            final Boards b = Boards.tier1();
            final GardenSession.Plant pl = b.plant(5, 5, "hushmoss", false);
            final int[][] at = { { 4, 5 }, { 6, 5 }, { 5, 4 }, { 5, 6 } };
            for (int k = 0; k < weeds; k++) b.top(at[k][0], at[k][1], new Top.Weed(TestData.id("thornrush"), 2));
            b.s.cells[b.s.index(t(5, 5))].plant = pl;
            final long before = pl.water;
            b.ticks(20);
            assertEquals(20L * (1 + 2 * weeds), before - pl.water, weeds + " weeds");
        }
    }

    @Test
    void theTileAcrossTheBoardIsNoNeighbour() {
        final Boards b = Boards.tier1();
        final int last = b.s.width - 1;
        final GardenSession.Plant pl = b.plant(last, 5, "hushmoss", false);
        b.top(0, 6, new Top.Weed(TestData.id("thornrush"), 2));   // the next one, counted row by row
        final long before = pl.water;
        b.ticks(20);
        assertEquals(20L, before - pl.water);
    }

    @Test
    void aDryPlantStopsGrowingWiltsAtItsTimeAndIsSavedASecondBefore() {
        final Boards b = Boards.tier1();
        final GardenSession.Plant pl = b.plant(5, 5, "dewcap", false);
        b.seconds(50);
        assertTrue(pl.dry);
        final long grownAtDry = pl.prog;
        b.seconds(44);
        assertEquals(grownAtDry, pl.prog, "no growth while dry");
        b.act(new Use(Mode.WATERING_CAN, t(5, 5)));
        assertFalse(pl.dry, "saved a second before wilting");
        b.ticks(1);
        assertEquals(grownAtDry + 1, pl.prog, "growth resumes");
        final Boards c = Boards.tier1();
        c.plant(5, 5, "dewcap", false);
        c.seconds(50 + 45);
        assertNull(c.plantAt(5, 5), "wilted at 45 s dry");
        assertTrue(c.tile(5, 5).tilled());
    }

    @Test
    void aPollinationDoublesDrainHalvesHardinessPausesWhileDryAndIsNeverSped() {
        final Boards b = Boards.tier1().mana(30);
        final GardenSession.Plant a = b.plant(3, 3, "dewcap", true);
        final GardenSession.Plant g = b.plant(4, 3, "glimmerbean", true);
        b.act(new Brush(t(3, 3), t(4, 3)));
        final GardenSession.Poll p = a.poll;
        assertEquals(b.s.secs(42.5), p.left);
        final long w = a.water;
        b.ticks(10);
        assertEquals(20, w - a.water, "drain doubled");
        b.act(new Use(Mode.WATERING_CAN, t(3, 3)));
        assertEquals(b.s.secs(42.5) - 10, p.left, "watering never shortens a pollination");
        g.dry = true;
        b.ticks(20);
        assertEquals(b.s.secs(42.5) - 10, p.left, "paused while a parent is dry");
        g.dry = false;
        // the doubled drain dries a Dewcap 25 s into a pollination: kept watered here, so the pollination runs out
        for (int k = 0; k < b.s.secs(42.5) - 10; k++) {
            assertNotNull(a.poll, "still pollinating at tick " + k);
            a.water = b.s.secs(50);
            g.water = b.s.secs(45);
            b.s.tick();
        }
        assertNull(a.poll);
        assertEquals(1, b.s.hand.get(new GardenSession.Seed(TestData.id("moonbell"), true, 1)));
        assertEquals(b.s.ripe(TestData.id("dewcap")), a.prog, "parents stay fully grown");
    }

    @Test
    void aPestEatsInItsTimeAndFasterWhilePollinating() {
        final Boards b = Boards.of(12, 12, "emberpod", "dewcap", "glimmerbean", "hushmoss");
        b.plant(5, 5, "dewcap", true);
        final PestState p = new PestState(new UUID(1, 1), TestData.id("nibbler"), 4, 5, 2, false, null, 0);
        b.s.pests.put(p.id(), p);
        b.s.pestReport(p.id(), new PestState.Report.Eating(t(5, 5)));
        // 8 x hardiness 2 / strength 1 = 16 s
        b.seconds(15.95);
        assertNotNull(b.plantAt(5, 5));
        b.seconds(0.1);
        assertNull(b.plantAt(5, 5));
        final Boards c = Boards.of(12, 12, "emberpod", "dewcap", "glimmerbean", "hushmoss").mana(30);
        c.plant(5, 5, "dewcap", true);
        c.plant(6, 5, "glimmerbean", true);
        c.act(new Brush(t(5, 5), t(6, 5)));
        c.s.pests.put(p.id(), p);
        c.s.pestReport(p.id(), new PestState.Report.Eating(t(5, 5)));
        c.seconds(8.05);
        assertNull(c.plantAt(5, 5), "8 s while pollinating");
        assertNull(c.plantAt(6, 5).poll, "the partner freed");
        assertFalse(c.s.hand.containsKey(new GardenSession.Seed(TestData.id("moonbell"), true, 1)), "no seed");
    }

    @Test
    void aBroughtCrossbreedStartsNoDefenceAndABredOneDoes() {
        final Boards b = Boards.tier1().tilled(3, 3).tilled(5, 5);
        b.seeds("moonbell", false, 0, 1).seeds("moonbell", true, 1, 1);
        b.act(new Plant(t(3, 3), TestData.id("moonbell"), false));
        assertFalse(b.plantAt(3, 3).defended);
        assertFalse(b.s.defenceRuns());
        b.act(new Plant(t(5, 5), TestData.id("moonbell"), true));
        assertTrue(b.plantAt(5, 5).defended);
        assertTrue(b.s.defenceRuns());
    }

    @Test
    void aDefenceEndsAtStageThreeAndWinsOnlyAtTheTiersRound() {
        // tier 9 asks two rounds: a round-1 plant grown ends its defence and wins nothing
        final Boards b = Boards.of(12, 12, "ashblossom", "glimmerbean", "brindlewort", "dewcap");
        assertEquals(2, b.s.rounds());
        b.tilled(3, 3).tilled(5, 5).seeds("sunthistle", true, 1, 1).seeds("wyrdrose", true, 2, 1);
        b.act(new Plant(t(3, 3), TestData.id("sunthistle"), true));
        keepWatered(b, b.s.ripe(TestData.id("sunthistle")) + 1, t(3, 3));
        assertFalse(b.plantAt(3, 3).defended);
        assertNull(b.host.won);
        assertTrue(b.s.grown().contains(TestData.id("sunthistle")));
        b.act(new Plant(t(5, 5), TestData.id("wyrdrose"), true));
        keepWatered(b, b.s.ripe(TestData.id("wyrdrose")) + 1, t(5, 5));
        assertEquals(Set.of(TestData.id("sunthistle"), TestData.id("wyrdrose")), b.host.won, "every species bred and defended");
        assertTrue(b.s.over());
    }

    @Test
    void twoDefendedPlantsGrownOnOneTickAreBothUnlocked() {
        // Fernwhistle and Sunthistle grow equally fast: two friends plant one each on the same tick, on either tile
        for (final boolean swapped : new boolean[] { false, true }) {
            final Boards b = Boards.tier1().tilled(3, 3).tilled(5, 5).seeds("fernwhistle", true, 1, 1).seeds("sunthistle", true, 1, 1);
            b.host.holders.add(FakeHost.SAM);
            assertTrue(b.act(new Plant(swapped ? t(5, 5) : t(3, 3), TestData.id("fernwhistle"), true)).applied());
            assertTrue(b.s.act(FakeHost.SAM, new Plant(swapped ? t(3, 3) : t(5, 5), TestData.id("sunthistle"), true)).applied());
            for (long k = b.s.ripe(TestData.id("fernwhistle")); k > 0; k--) {
                assertNull(b.host.won, k + " ticks early");
                b.plantAt(3, 3).water = b.plantAt(5, 5).water = 40;
                b.s.tick();
            }
            assertEquals(Set.of(TestData.id("fernwhistle"), TestData.id("sunthistle")), b.host.won, "swapped: " + swapped);
            for (final Tile at : List.of(t(3, 3), t(5, 5))) assertFalse(((Top.Plant) b.host.board.get(at).top()).defended(), "no plant is left marked as defended");
        }
    }

    @Test
    void theFastestAndTheSlowestDataThatLoadsStillCounts() {
        final TrellisReaders.Files f = TestData.files();
        final JsonObject tier = f.tiers().get(TestData.id("tier5")).getAsJsonObject();
        for (final String key : List.of("weed_interval", "pest_interval")) tier.addProperty(key, 0.05);
        tier.addProperty("defence_multiplier", 100);
        final JsonObject settings = f.settings().get(TestData.id("settings")).getAsJsonObject();
        for (final String key : List.of("water_boost", "refill")) settings.addProperty(key, 1_000_000);
        for (final String key : List.of("water", "growth", "wilt", "fertility")) f.species().get(TestData.id("dewcap")).getAsJsonObject().addProperty(key, 1_000_000);
        final TrellisReaders.Loaded l = TrellisReaders.read(f);
        assertEquals(List.of(), l.refused());
        final GardenSession s = GardenSession.begin(TestData.ids("saltreed", "dewcap", "glimmerbean", "thimbleroot"), 12, 12, 42, l.data(), new FakeHost()).session();
        s.testPutPlant(t(5, 5), TestData.id("dewcap"));
        s.plantAt(t(5, 5)).defended = true;
        s.tick();
        assertEquals(s.tierDef.pestCap(), s.pests.size(), "a rush of 100 pests a tick stops at the cap, and the tick ends");
        assertEquals(1, s.plantAt(t(5, 5)).prog, "the slowest plant grows a tick at a time");
        assertTrue(s.act(FakeHost.ALEX, new Use(Mode.WATERING_CAN, t(5, 5))).applied());
        assertEquals(20_000_001, s.plantAt(t(5, 5)).prog, "a watering adds the boost, and never turns it around");
        final int left = s.available(Mode.WATERING_CAN);
        for (int k = 0; k < 20; k++) s.tick();
        assertEquals(left, s.available(Mode.WATERING_CAN), "a charge that takes days is not back in a second");
    }

    @Test
    void aDefendedPlantEatenEndsItsDefenceWithNoLoss() {
        final Boards b = Boards.tier1().tilled(5, 5).seeds("moonbell", true, 1, 1);
        b.act(new Plant(t(5, 5), TestData.id("moonbell"), true));
        b.ticks(GardenSession.VIEW_EVERY);
        assertTrue(b.host.views.getLast().defence(), "the view says it is defended");
        b.s.kill(b.s.index(t(5, 5)));
        assertFalse(b.s.defenceRuns());
        b.ticks(GardenSession.VIEW_EVERY);
        assertFalse(b.host.views.getLast().defence(), "and that it is no more");
        assertNull(b.host.failed);
        assertFalse(b.s.over());
    }

    @Test
    void weedsSpreadOnlyToEmptyTilesEdgeIncluded() {
        final Boards b = Boards.tier5();
        b.s.weedAcc = -1e9;  // no arrivals here
        b.top(0, 5, new Top.Weed(TestData.id("creepvine"), 1));
        b.top(0, 4, new Top.Rock(1));
        b.plant(1, 5, "dewcap", false);
        b.seconds(60);
        // its only empty neighbour is (0, 6), on the edge
        assertInstanceOf(Top.Weed.class, b.tile(0, 6).top());
        assertInstanceOf(Top.Rock.class, b.tile(0, 4).top());
        assertNotNull(b.plantAt(1, 5));
    }

    @Test
    void weedArrivalsCountAtMost196TilesAndLandAnywhereEmpty() {
        final Boards small = Boards.tier5();
        final Boards large = Boards.of(26, 26, "saltreed", "dewcap", "glimmerbean", "thimbleroot");
        small.s.weedAcc = 0;
        large.s.weedAcc = 0;
        small.seconds(40);
        large.seconds(40);
        // 40 s at one per 40 s per 100 tiles: 1.44 on 144 tiles, 1.96 on 676 (capped)
        assertEquals(1, weeds(small));
        assertEquals(1, weeds(large));
        large.seconds(40);
        // creepvine first spreads 60 s after it lands, and the first landed near 20 s, so by 80 s at most one spread
        assertTrue(weeds(large) == 3 || weeds(large) == 4, "3.92 arrivals by 80 s, plus at most one spread: " + weeds(large));
        final Boards none = Boards.tier1();
        none.seconds(120);
        assertEquals(0, weeds(none), "tier 1 has no weeds");
    }

    private static int weeds(final Boards b) {
        int n = 0;
        for (final GardenSession.Cell c : b.s.cells) if (c.top instanceof Top.Weed) n++;
        return n;
    }

    @Test
    void anEndedSessionLeavesNoPlantPollinating() {
        final Boards b = Boards.tier1().mana(30);
        b.plant(3, 3, "dewcap", true);
        b.plant(4, 3, "glimmerbean", true);
        b.act(new Brush(t(3, 3), t(4, 3)));
        assertTrue(((Top.Plant) b.tile(3, 3).top()).pollinating());
        b.s.timerRanOut();
        assertNull(b.plantAt(3, 3).poll);
        assertFalse(((Top.Plant) b.tile(3, 3).top()).pollinating(), "the placed tile too");
        assertFalse(((Top.Plant) b.host.board.get(t(4, 3)).top()).pollinating());
    }

    @Test
    void pestArrivalsKeepUnderTheCapAndComeFromTheEdge() {
        final Boards b = Boards.of(12, 12, "emberpod", "dewcap", "glimmerbean", "hushmoss");
        b.seconds(40 * 10);
        assertEquals(6, b.pests().size(), "tier 3: at most 6");
        for (final PestState p : b.pests()) {
            assertTrue(b.s.cells[b.s.index(t((int) p.x(), (int) p.z()))].edge);
        }
        final Boards none = Boards.tier1();
        none.seconds(400);
        assertTrue(none.pests().isEmpty());
        // a tier that spawns none still lets a pest already there eat (a test's pest, the host rows' burrow board)
        none.plant(5, 5, "dewcap", true);
        final PestState p = new PestState(new UUID(2, 2), TestData.id("nibbler"), 4, 5, 2, false, null, 0);
        none.s.pests.put(p.id(), p);
        none.s.pestReport(p.id(), new PestState.Report.Eating(t(5, 5)));
        none.seconds(16.05);
        assertNull(none.plantAt(5, 5), "eaten in its 16 s at a tier with no pests in its mix");
        assertFalse(none.s.pest(p.id()).orElseThrow().under(), "a walker stays above ground");
        // a burrowing pest goes back under the tick its meal ends, so it never travels seen
        none.plant(7, 7, "dewcap", true);
        final PestState g = new PestState(new UUID(3, 3), TestData.id("grubling"), 6, 7, 3, true, null, 0);
        none.s.pests.put(g.id(), g);
        none.s.pestReport(g.id(), new PestState.Report.Eating(t(7, 7)));
        assertFalse(none.s.pest(g.id()).orElseThrow().under(), "surfaced to eat");
        none.seconds(8.05);   // 8 x hardiness 2 / strength 2
        assertNull(none.plantAt(7, 7));
        assertTrue(none.s.pest(g.id()).orElseThrow().under(), "under again as the meal ends");
    }

    @Test
    void theTimerIsTheHostsAndEndsTheSessionLost() {
        final Boards b = Boards.tier5();
        b.top(3, 3, new Top.Weed(TestData.id("creepvine"), 1));
        b.s.timerRanOut();
        assertEquals("trellis.end.timer", b.host.failed);
        assertTrue(b.s.over());
        assertInstanceOf(Top.None.class, b.tile(3, 3).top(), "weeds vanish (G7)");
        final long t = b.s.now();
        b.s.tick();
        assertEquals(t, b.s.now(), "an ended session does not tick");
    }

    @Test
    void aPlayerNoticesWhatHappensAndNotTheBoardLaidOrClearedAway() {
        final FakeHost laid = new FakeHost();
        assertTrue(GardenSession.begin(TestData.ids("dewcap", "glimmerbean", "thimbleroot", "hushmoss"), 12, 12, 42, TestData.data(), laid).ok());
        assertEquals(144, laid.placements.size());
        assertEquals(List.of(), laid.shown, "a board only being laid");
        final Boards b = Boards.tier1();
        b.host.shown.clear();
        b.act(new Use(Mode.MATTOCK, t(5, 5)));
        assertEquals(List.of(t(5, 5)), b.host.shown);
        b.top(3, 3, new Top.Weed(TestData.id("thornrush"), 2));
        b.host.shown.clear();
        b.s.timerRanOut();
        assertInstanceOf(Top.None.class, b.tile(3, 3).top());
        assertEquals(List.of(), b.host.shown, "every weed goes at once as a garden ends");
    }

    @Test
    void aWaitForAChargeIsToldAgainEachSecondAndAQuietGardenSaysNothing() {
        final Boards b = Boards.tier1();
        final int quiet = b.host.views.size();
        b.ticks(100);
        assertEquals(quiet, b.host.views.size(), "nothing changed");
        b.act(new Use(Mode.MATTOCK, t(5, 5)));
        for (int k = 0; k < 100; k++) {
            b.ticks(1);
            final int told = b.host.views.getLast().charges().get(0).returning().stream().findFirst().orElse(Integer.MAX_VALUE);
            final int left = b.s.view().charges().get(0).returning().get(0);
            if (k >= GardenSession.VIEW_EVERY) assertTrue(told - left <= GardenSession.WAIT_TOLD_EVERY, "at tick " + k + " the last view says " + told + " and " + left + " are left");
        }
        final int sent = b.host.views.size() - quiet;
        assertTrue(sent <= 7, "not each tick: " + sent);
    }

    /** The rules look at a tile, and at the view, only when something may have changed: over whole gardens, nothing that did is missed. */
    @Test
    void theTilesAndTheViewAreTrueAfterEveryTick() {
        final String[][] fours = { { "saltreed", "dewcap", "glimmerbean", "thimbleroot" }, { "glimmerbean", "brindlewort", "ashblossom", "starglass" } };
        for (final String[] four : fours) {
            final FakeHost host = new FakeHost();
            final GardenSession s = GardenSession.begin(TestData.ids(four), 12, 12, 1000, TestData.data(), host).session();
            final long[] sent = { 0, host.views.size() };
            ScriptedPlayer.play(s, ScriptedPlayer.Style.PROMPT, 0, (int) s.tierDef.timer(), () -> {
                for (int i = 0; i < s.cells.length; i++) {
                    final Tile at = s.at(i);
                    assertEquals(s.state(i), host.board.get(at), () -> "the tile " + at + " at tick " + s.now());
                }
                if (host.views.size() != sent[1]) {
                    sent[0] = s.now();
                    sent[1] = host.views.size();
                }
                if (s.now() - sent[0] >= GardenSession.VIEW_EVERY) assertEquals(bare(s.view()), bare(host.views.getLast()), "the view at tick " + s.now());
            });
            assertTrue(sent[1] > 20, "a garden that was played: " + sent[1] + " views");
        }
    }

    /** Each thing a view says, changed with nothing else beside it: the scripted gardens change most of them only in company. */
    @Test
    void aChangeOfAnyOneThingIsTold() {
        final Boards b = Boards.tier5().tilled(6, 6);
        b.plant(5, 5, "dewcap", false);
        b.s.trowelUses = 2;
        toldSoon(b, "two uses of the trowel");
        assertTrue(b.act(new Trowel(t(5, 5), t(6, 6))).applied());
        toldSoon(b, "one use of it");
        b.s.charges[0].cap++;
        toldSoon(b, "a raised cap");
        b.s.bestRound++;
        toldSoon(b, "a better round");
        for (final GardenSession.Seed only : List.of(new GardenSession.Seed(TestData.id("dewcap"), false, 0), new GardenSession.Seed(TestData.id("moonbell"), false, 0),
                new GardenSession.Seed(TestData.id("moonbell"), true, 0), new GardenSession.Seed(TestData.id("moonbell"), true, 1))) {
            b.s.hand.clear();
            b.s.hand.put(only, 1);
            toldSoon(b, "one seed, " + only);
        }
    }

    private static void toldSoon(final Boards b, final String what) {
        b.ticks(GardenSession.VIEW_EVERY);
        assertEquals(bare(b.s.view()), bare(b.host.views.getLast()), what);
    }

    /** What a view says, without how long each charge still takes. */
    private static List<Object> bare(final GardenView v) {
        final List<Object> out = new ArrayList<>(List.of(v.mana(), v.trowelUses(), v.bestRound(), v.hand(), v.defence(), v.over()));
        for (final GardenView.Charges c : v.charges()) out.add(List.of(c.available(), c.cap(), c.spares(), c.returning().size()));
        return out;
    }

    private static void keepWatered(final Boards b, final long ticks, final Tile t) {
        for (long k = 0; k < ticks && !b.s.over(); k++) {
            final GardenSession.Plant pl = b.s.plantAt(t);
            if (pl != null && pl.water < 40) pl.water = b.s.secs(b.s.sp(pl.species).water());
            b.s.tick();
        }
    }
}
