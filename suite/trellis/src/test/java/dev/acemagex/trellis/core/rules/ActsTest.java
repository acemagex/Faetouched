package dev.acemagex.trellis.core.rules;

import static dev.acemagex.trellis.core.rules.Boards.t;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.FakeHost;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.data.TrellisReaders;
import dev.acemagex.trellis.core.rules.GardenAct.Brush;
import dev.acemagex.trellis.core.rules.GardenAct.Buy;
import dev.acemagex.trellis.core.rules.GardenAct.HitPest;
import dev.acemagex.trellis.core.rules.GardenAct.Plant;
import dev.acemagex.trellis.core.rules.GardenAct.Trowel;
import dev.acemagex.trellis.core.rules.GardenAct.Use;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Every act of the sketch's section 8, and every refusal spending nothing. */
class ActsTest {

    private static void refusedSpendingNothing(final Boards b, final GardenAct act, final String reason) {
        final double mana = b.s.mana;
        final int[] avail = { b.s.available(Mode.MATTOCK), b.s.available(Mode.WATERING_CAN), b.s.available(Mode.SCYTHE) };
        final GardenAct.Outcome o = b.act(act);
        assertFalse(o.applied(), "applied: " + act);
        assertEquals(reason, o.reason());
        assertEquals(mana, b.s.mana, "mana spent by a refusal");
        assertEquals(avail[0], b.s.available(Mode.MATTOCK));
        assertEquals(avail[1], b.s.available(Mode.WATERING_CAN));
        assertEquals(avail[2], b.s.available(Mode.SCYTHE));
    }

    @Test
    void theMattockTillsAndBreaksRocksAndNeverTheEdge() {
        final Boards b = Boards.tier1();
        assertTrue(b.act(new Use(Mode.MATTOCK, t(3, 3))).applied());
        assertTrue(b.tile(3, 3).tilled());
        b.s.tick();
        refusedSpendingNothing(b, new Use(Mode.MATTOCK, t(3, 3)), "trellis.refuse.mattock");
        refusedSpendingNothing(b, new Use(Mode.MATTOCK, t(0, 3)), "trellis.refuse.edge");
        b.top(4, 4, new Top.Rock(3));
        b.s.tick();
        b.act(new Use(Mode.MATTOCK, t(4, 4)));
        assertEquals(new Top.Rock(2), b.tile(4, 4).top());
        b.s.tick();
        b.act(new Use(Mode.MATTOCK, t(4, 4)));
        b.s.tick();
        assertEquals(new Top.Rock(1), b.tile(4, 4).top());
        refusedSpendingNothing(b, new Use(Mode.MATTOCK, t(4, 4)), "trellis.refuse.no_charge");
    }

    @Test
    void twoActsOnOneTileInOneTickTheSecondRefused() {
        final Boards b = Boards.tier1();
        b.top(4, 4, new Top.Rock(3));
        assertTrue(b.act(new Use(Mode.MATTOCK, t(4, 4))).applied());
        refusedSpendingNothing(b, new Use(Mode.MATTOCK, t(4, 4)), "trellis.refuse.busy");
        b.s.tick();
        assertTrue(b.act(new Use(Mode.MATTOCK, t(4, 4))).applied());
    }

    @Test
    void aStrangerAndAnEndedSessionAreRefused() {
        final Boards b = Boards.tier1();
        assertEquals("trellis.refuse.not_holder", b.s.act(FakeHost.SAM, new Use(Mode.MATTOCK, t(3, 3))).reason());
        b.s.end(Kinds.EndKind.FAILED);
        assertEquals("trellis.refuse.over", b.act(new Use(Mode.MATTOCK, t(3, 3))).reason());
    }

    @Test
    void eachChargeRefillsOnItsOwnTimer() {
        final Boards b = Boards.tier1();
        assertEquals(3, b.s.available(Mode.MATTOCK));
        b.act(new Use(Mode.MATTOCK, t(3, 3)));
        b.act(new Use(Mode.MATTOCK, t(3, 4)));
        assertEquals(1, b.s.available(Mode.MATTOCK));
        b.seconds(5);
        b.act(new Use(Mode.MATTOCK, t(3, 5)));
        assertEquals(0, b.s.available(Mode.MATTOCK));
        b.seconds(10);   // 15 s after the first two: both back together
        assertEquals(2, b.s.available(Mode.MATTOCK));
        b.seconds(5);
        assertEquals(3, b.s.available(Mode.MATTOCK));
    }

    @Test
    void aRaiseAddsOneChargeAndNothingElse() {
        final Boards b = Boards.tier1().mana(100);
        final long refill = b.s.secs(b.s.settings.refill());
        assertTrue(b.act(new Buy(Purchase.RAISE, Mode.MATTOCK)).applied());
        assertEquals(90, b.s.mana);
        assertEquals(4, b.s.available(Mode.MATTOCK));
        assertEquals(refill, b.s.secs(b.s.settings.refill()));
        assertTrue(b.act(new Buy(Purchase.RAISE, Mode.MATTOCK)).applied());
        assertEquals(70, b.s.mana, "the second raise costs 20");
        b.s.charges[0].cap = 8;
        refusedSpendingNothing(b, new Buy(Purchase.RAISE, Mode.MATTOCK), "trellis.refuse.raise.max");
        refusedSpendingNothing(b, new Buy(Purchase.RAISE, Mode.FIST), "trellis.refuse.mode");
    }

    @Test
    void aSpareOnlyFromTierFiveAndOnlyAtNoneAndUsedOnce() {
        final Boards one = Boards.tier1().mana(100);
        for (int k = 0; k < 3; k++) one.act(new Use(Mode.MATTOCK, t(2 + k, 2)));
        refusedSpendingNothing(one, new Buy(Purchase.SPARE, Mode.MATTOCK), "trellis.refuse.tier");
        final Boards b = Boards.tier5().mana(100);
        refusedSpendingNothing(b, new Buy(Purchase.SPARE, Mode.MATTOCK), "trellis.refuse.spare.have");
        for (int k = 0; k < 3; k++) b.act(new Use(Mode.MATTOCK, t(2 + k, 2)));
        assertTrue(b.act(new Buy(Purchase.SPARE, Mode.MATTOCK)).applied());
        assertEquals(96, b.s.mana);
        assertEquals(1, b.s.available(Mode.MATTOCK));
        assertTrue(b.act(new Use(Mode.MATTOCK, t(5, 2))).applied());
        b.seconds(15);
        assertEquals(3, b.s.available(Mode.MATTOCK), "the spare never refills: three back, not four");
    }

    @Test
    void theTrowelFromTierFourWithinTheBoardAndNeverOntoTheEdge() {
        final Boards one = Boards.tier1().mana(100);
        refusedSpendingNothing(one, new Buy(Purchase.TROWEL, null), "trellis.refuse.tier");
        final Boards b = Boards.of(12, 12, "sunthistle", "dewcap", "glimmerbean", "thimbleroot").mana(100);
        assertEquals(4, b.s.tier());
        refusedSpendingNothing(b, new Trowel(t(3, 3), t(4, 4)), "trellis.refuse.trowel.none");
        assertTrue(b.act(new Buy(Purchase.TROWEL, null)).applied());
        assertEquals(88, b.s.mana);
        final GardenSession.Plant pl = b.plant(3, 3, "dewcap", false);
        pl.enchanted = true;
        b.tilled(4, 4).tilled(0, 4);
        refusedSpendingNothing(b, new Trowel(t(3, 3), t(0, 4)), "trellis.refuse.edge");
        b.ring(4, 4);
        assertTrue(b.act(new Trowel(t(3, 3), t(4, 4))).applied());
        assertNull(b.plantAt(3, 3));
        assertTrue(b.tile(3, 3).tilled());
        assertTrue(b.plantAt(4, 4).enchanted, "enchanted kept");
        assertEquals(2, b.s.trowelUses);
    }

    @Test
    void wateringSpeedsAnOrdinaryPlantAndNeverOneBredHere() {
        final Boards b = Boards.tier1();
        final GardenSession.Plant ordinary = b.plant(3, 3, "moonbell", false);
        b.seeds("moonbell", true, 1, 1).tilled(5, 5);
        assertTrue(b.act(new Plant(t(5, 5), TestData.id("moonbell"), true)).applied());
        final GardenSession.Plant bred = b.plantAt(5, 5);
        assertTrue(bred.magical && bred.defended);
        assertTrue(((TileState.Top.Plant) b.host.board.get(t(5, 5)).top()).magical(), "the mark is shown to watchers");
        assertFalse(ordinary.magical, "a crossbreed brought or summoned grows as a standard one (G21)");
        b.s.tick();   // planting took this tick on (5, 5): water it on the next
        assertTrue(b.act(new Use(Mode.WATERING_CAN, t(3, 3))).applied());
        assertTrue(b.act(new Use(Mode.WATERING_CAN, t(5, 5))).applied(), "the watering itself applies");
        assertEquals(b.s.secs(5) + 1, ordinary.prog);
        assertEquals(1, bred.prog, "one tick's growth, no boost");
    }

    @Test
    void theMarkFollowsAPlantMovedByTheTrowel() {
        final Boards b = Boards.of(12, 12, "sunthistle", "dewcap", "glimmerbean", "thimbleroot").mana(100);
        b.act(new GardenAct.Buy(Kinds.Purchase.TROWEL, null));
        b.seeds("moonbell", true, 1, 1).tilled(5, 5).tilled(7, 7);
        b.act(new Plant(t(5, 5), TestData.id("moonbell"), true));
        b.s.tick();
        assertTrue(b.act(new Trowel(t(5, 5), t(7, 7))).applied());
        assertTrue(b.plantAt(7, 7).magical);
        b.s.tick();
        b.act(new Use(Mode.WATERING_CAN, t(7, 7)));
        assertEquals(2, b.plantAt(7, 7).prog, "still never sped");
    }

    @Test
    void wateringADryPlantOnlyLiftsTheDryness() {
        final Boards b = Boards.tier1();
        final GardenSession.Plant pl = b.plant(3, 3, "dewcap", false);
        pl.dry = true;
        pl.water = 0;
        b.act(new Use(Mode.WATERING_CAN, t(3, 3)));
        assertFalse(pl.dry);
        assertEquals(b.s.secs(50), pl.water);
        assertEquals(0, pl.prog);
        refusedSpendingNothing(b, new Use(Mode.WATERING_CAN, t(4, 4)), "trellis.refuse.can");
    }

    @Test
    void theScytheCutsGrassWeedsAndPlantsAndWorksOnTheEdge() {
        final Boards b = Boards.tier1();
        b.top(3, 3, new Top.Grass(true));
        b.act(new Use(Mode.SCYTHE, t(3, 3)));
        assertEquals(new Top.Grass(false), b.tile(3, 3).top());
        b.top(0, 5, new Top.Weed(TestData.id("thornrush"), 2));
        b.act(new Use(Mode.SCYTHE, t(0, 5)));
        assertEquals(new Top.Weed(TestData.id("thornrush"), 1), b.tile(0, 5).top());
        b.s.tick();
        b.act(new Use(Mode.SCYTHE, t(0, 5)));
        assertInstanceOf(Top.None.class, b.tile(0, 5).top());
        b.plant(6, 6, "dewcap", true);
        refusedSpendingNothing(b, new Use(Mode.SCYTHE, t(6, 6)), "trellis.refuse.no_charge");
        b.seconds(15);
        assertTrue(b.act(new Use(Mode.SCYTHE, t(6, 6))).applied());
        assertNull(b.plantAt(6, 6));
        assertTrue(b.tile(6, 6).tilled());
        refusedSpendingNothing(b, new Use(Mode.SCYTHE, t(7, 7)), "trellis.refuse.scythe");
    }

    @Test
    void plantingNeedsAnInteriorTilledEmptyTileAndTheSeed() {
        final Boards b = Boards.tier1();
        b.tilled(0, 4);
        refusedSpendingNothing(b, new Plant(t(0, 4), TestData.id("dewcap"), false), "trellis.refuse.edge");
        refusedSpendingNothing(b, new Plant(t(4, 4), TestData.id("dewcap"), false), "trellis.refuse.plant.tile");
        b.tilled(4, 4);
        refusedSpendingNothing(b, new Plant(t(4, 4), TestData.id("moonbell"), false), "trellis.refuse.plant.seed");
        b.ring(4, 4);
        assertTrue(b.act(new Plant(t(4, 4), TestData.id("dewcap"), false)).applied());
        final GardenSession.Plant pl = b.plantAt(4, 4);
        assertTrue(pl.enchanted);
        assertFalse(pl.defended, "a brought seed starts no defence");
        assertEquals(1, b.s.hand.get(new GardenSession.Seed(TestData.id("dewcap"), false, 0)));
    }

    @Test
    void theFistHarvestsAGroupJoinedCardinally() {
        final Boards b = Boards.tier1().mana(0);
        // an L of three Dewcaps, a fourth touching only at a corner, one dry beside them
        b.plant(3, 3, "dewcap", true);
        b.plant(4, 3, "dewcap", true);
        b.plant(4, 4, "dewcap", true);
        b.plant(5, 5, "dewcap", true);
        b.plant(2, 3, "dewcap", true).dry = true;
        b.plantAt(3, 3).enchanted = true;
        assertTrue(b.act(new Use(Mode.FIST, t(4, 4))).applied());
        // n = 3: multiplier 1.5; shares 2x2 (enchanted) + 2 + 2 = 8 -> 12
        assertEquals(12, b.s.mana);
        assertEquals(0, b.plantAt(3, 3).prog);
        assertEquals(b.s.ripe(TestData.id("dewcap")), b.plantAt(5, 5).prog, "a corner is no join");
        assertEquals(b.s.ripe(TestData.id("dewcap")), b.plantAt(2, 3).prog, "a dry plant is left out");
        refusedSpendingNothing(b, new Use(Mode.FIST, t(3, 3)), "trellis.refuse.harvest");
    }

    @Test
    void theMultiplierStopsAtItsMax() {
        final Boards b = Boards.tier1().mana(0);
        for (int x = 1; x <= 10; x++) b.plant(x, 5, "dewcap", true);
        b.act(new Use(Mode.FIST, t(1, 5)));
        assertEquals(60, b.s.mana, "ten Dewcaps: 3 x 20");
    }

    @Test
    void whatTheManaIsShownAsCanBeSpent() {
        // three plants of 15 at 1 + 0.2 x 2 make 62.99999999999999 as doubles, and 63 by the contract and in the view
        final TrellisReaders.Files f = TestData.files();
        final JsonObject settings = f.settings().get(TestData.id("settings")).getAsJsonObject();
        settings.add("harvest", JsonParser.parseString("{\"step\":0.2,\"max\":3}"));
        settings.add("prices", JsonParser.parseString("{\"summon\":63,\"raise\":63,\"spare\":63,\"trowel\":63,\"brush_per_difficulty\":21}"));
        f.species().get(TestData.id("dewcap")).getAsJsonObject().addProperty("mana", 15);
        f.species().get(TestData.id("moonbell")).getAsJsonObject().addProperty("difficulty", 3);
        final GardenData data = TrellisReaders.read(f).data();
        for (final GardenAct spends : List.of(new Buy(Purchase.SUMMON, null), new Buy(Purchase.RAISE, Mode.SCYTHE), new Buy(Purchase.SPARE, Mode.SCYTHE),
                new Buy(Purchase.TROWEL, null), new Brush(t(8, 8), t(9, 8)))) {
            final GardenSession s = GardenSession.begin(TestData.ids("saltreed", "dewcap", "glimmerbean", "thimbleroot"), 12, 12, 42, data, new FakeHost()).session();
            s.mana = 0;
            s.charges[2].cap = 0;   // none left of the scythe's: a spare may be bought
            for (final Tile at : List.of(t(3, 3), t(4, 3), t(5, 3), t(8, 8), t(9, 8))) {
                s.testPutPlant(at, TestData.id(at.equals(t(9, 8)) ? "glimmerbean" : "dewcap"));
                s.plantAt(at).prog = s.ripe(s.plantAt(at).species);
            }
            assertTrue(s.act(FakeHost.ALEX, new Use(Mode.FIST, t(4, 3))).applied());
            assertEquals(63, s.view().mana());
            assertTrue(s.act(FakeHost.ALEX, spends).applied(), "63 shown and 63 asked: " + spends);
            assertEquals(0, s.mana(), "nothing left, and never less than nothing: " + spends);
            assertEquals("trellis.refuse.mana", s.act(FakeHost.ALEX, new Buy(Purchase.SUMMON, null)).reason());
        }
    }

    @Test
    void theBrushNeedsAChildAdjacencyRipenessAndMana() {
        final Boards b = Boards.tier1().mana(29);
        b.plant(3, 3, "dewcap", true);
        b.plant(4, 3, "glimmerbean", true);
        b.plant(3, 4, "thimbleroot", true);
        b.plant(6, 6, "glimmerbean", true);
        refusedSpendingNothing(b, new Brush(t(3, 3), t(3, 4)), "trellis.refuse.brush.no_child");
        refusedSpendingNothing(b, new Brush(t(3, 3), t(6, 6)), "trellis.refuse.brush.adjacent");
        refusedSpendingNothing(b, new Brush(t(3, 3), t(4, 3)), "trellis.refuse.mana");
        b.mana(30);
        assertTrue(b.act(new Brush(t(3, 3), t(4, 3))).applied());
        assertEquals(0, b.s.mana, "Moonbell: 6 x 5");
        assertNotNull(b.plantAt(3, 3).poll);
        refusedSpendingNothing(b, new Brush(t(3, 3), t(4, 3)), "trellis.refuse.busy");
        b.s.tick();
        refusedSpendingNothing(b, new Brush(t(3, 3), t(4, 3)), "trellis.refuse.brush.ready");
    }

    @Test
    void theBrushRefusesAPlantNotFullyGrownDryOrDefended() {
        final Boards b = Boards.tier1().mana(100);
        b.plant(3, 3, "dewcap", true);
        final GardenSession.Plant g = b.plant(4, 3, "glimmerbean", false);
        refusedSpendingNothing(b, new Brush(t(3, 3), t(4, 3)), "trellis.refuse.brush.ready");
        g.prog = b.s.ripe(g.species);
        g.dry = true;
        refusedSpendingNothing(b, new Brush(t(3, 3), t(4, 3)), "trellis.refuse.brush.ready");
        g.dry = false;
        g.defended = true;
        refusedSpendingNothing(b, new Brush(t(3, 3), t(4, 3)), "trellis.refuse.brush.ready");
        g.defended = false;
        assertTrue(b.act(new Brush(t(3, 3), t(4, 3))).applied(), "the control: the same pair, ready, is brushed");
    }

    @Test
    void aSummonIsWeightedTowardsTheEasierSeeds() {
        final Boards b = Boards.tier1();
        final int[] counts = new int[4];
        for (int k = 0; k < 10_000; k++) {
            final String sp = Purchases.summonPick(b.s);
            counts[b.s.four.indexOf(sp)]++;
        }
        // weights 1, 1/2, 1/2, 1/3 of 7/3: 3/7, 3/14, 3/14, 1/7
        assertEquals(10_000 * 3 / 7.0, counts[0], 300);
        assertEquals(10_000 * 3 / 14.0, counts[1], 300);
        assertEquals(10_000 / 7.0, counts[3], 300);
        b.mana(7);
        refusedSpendingNothing(b, new Buy(Purchase.SUMMON, null), "trellis.refuse.mana");
        b.mana(8);
        assertTrue(b.act(new Buy(Purchase.SUMMON, null)).applied());
    }

    @Test
    void aHitOnAPestAnywhereButUnderGround() {
        final Boards b = Boards.of(12, 12, "emberpod", "dewcap", "glimmerbean", "hushmoss");
        final PestState p = new PestState(new UUID(9, 9), TestData.id("nibbler"), 0, 3, 2, false, null, 0);
        b.s.pests.put(p.id(), p);
        assertTrue(b.act(new HitPest(p.id())).applied(), "a pest on the edge can be hit");
        assertEquals(1, b.s.pests.get(p.id()).health());
        b.s.pests.put(p.id(), b.s.pests.get(p.id()).under(true));
        refusedSpendingNothing(b, new HitPest(p.id()), "trellis.refuse.pest.under");
        b.s.pestReport(p.id(), new PestState.Report.Surfaced());
        assertTrue(b.act(new HitPest(p.id())).applied());
        assertFalse(b.s.pests.containsKey(p.id()));
    }

    @Test
    void aPlayerNeverSpeaksForAPest() {
        final Boards b = Boards.tier1();
        final GardenAct.Outcome o = b.s.act(dev.acemagex.trellis.FakeHost.ALEX, new GardenAct.PestReport(new java.util.UUID(1, 2), new PestState.Report.Gone()));
        assertEquals("trellis.refuse.mode", o.reason());
    }
}
