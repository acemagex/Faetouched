package dev.acemagex.anneal.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.anneal.rules.Burn.Pull;
import dev.acemagex.anneal.rules.Burn.Zone;
import java.util.List;
import java.util.Random;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A charge smelted with the shipped numbers, tick by tick, by smiths of every kind: what their eyes and hands earn, and what can take their metal. */
class BurnTest {

    private static final Bloomery FURNACE = Forge.DEFS.bloomeries().get(ResourceLocation.parse("anneal:bloomery"));
    private static final Smelt IRON = Forge.DEFS.charges().get(ResourceLocation.parse("anneal:bog_iron")).smelt(Forge.IRON);
    private static final int BURNS = 200;
    private static final int LONGEST = 20 * 600;
    private static final int PLENTY = 1_000_000;
    /** How far the flame drifts on charcoal, on coal, and on whatever no fuel file names. */
    private static final double STEADY = Forge.DEFS.fuels().get(ResourceLocation.parse("anneal:charcoal")).drift();
    private static final double FAIR = Forge.DEFS.fuels().get(ResourceLocation.parse("anneal:coal")).drift();
    private static final double WILD = FURNACE.drift();

    /** Whether this smith's key goes down now. */
    private interface Smith {
        boolean pulls(int tick, double flame, int last);
    }

    /** How a charge ended. */
    private record End(Charge charge, int layers, int soonest) {
        int lost() {
            return layers - charge.made();
        }
    }

    private static End smelted(final Smith smith, final int layers, final long seed, final double drift) {
        Burn burn = Burn.lit(Charge.of(layers, seed), PLENTY, drift);
        int last = -FURNACE.stroke();
        int told = -1;
        int soonest = LONGEST;
        for (int t = 1; t < LONGEST && !burn.charge().over(); t++) {
            if (t - last >= FURNACE.stroke() && smith.pulls(t, burn.flame(FURNACE, IRON), last)) {
                final Burn.Pulled p = burn.pulled(FURNACE, IRON, true);
                burn = p.burn();
                last = t;
                if (p.pull() == Pull.TOLD) told = t;
                if (p.pull() == Pull.BURNT_AWAY) {
                    assertTrue(told >= 0, "a layer burnt away with no word before it");
                    soonest = Math.min(soonest, t - told);
                    told = -1;
                }
            }
            burn = burn.step(FURNACE, IRON);
            if (burn.zone(FURNACE, IRON) != Zone.WHITE) told = -1;
        }
        return new End(burn.charge(), layers, soonest);
    }

    /** Sees the flame with an error, and pulls some ticks after it fell under a heat, until it is over another. */
    private static Smith watcher(final double low, final double high, final int late, final double error, final Random random) {
        return new Smith() {
            private int act = -1;

            @Override
            public boolean pulls(final int tick, final double flame, final int last) {
                final double seen = flame + (random.nextDouble() - 0.5) * 2 * error;
                if (seen < low && act < 0) act = tick + late;
                if (act < 0 || tick < act) return false;
                if (seen < high) return true;
                act = -1;
                return false;
            }
        };
    }

    private static Smith early(final Random random) {
        return watcher(1040, 1090, 8, 15, random);
    }

    private interface Hire {
        Smith smith(Random random);
    }

    /** The mean Purity of many charges, in percent, and the mean of the layers lost. A charge that is never done counts as a Purity of 0. */
    private static double[] mean(final Hire hire, final int layers) {
        return mean(hire, layers, STEADY);
    }

    private static double[] mean(final Hire hire, final int layers, final double drift) {
        double purity = 0;
        double lost = 0;
        for (int i = 0; i < BURNS; i++) {
            final End end = smelted(hire.smith(new Random(i)), layers, i * 7919L, drift);
            purity += end.charge().over() ? end.charge().purity() : 0;
            lost += end.lost();
        }
        return new double[] {purity / BURNS, lost / BURNS};
    }

    private static void between(final double low, final double high, final double is, final String what) {
        assertTrue(is >= low && is <= high, what + ": " + is + ", not from " + low + " to " + high);
    }

    @Test
    void whoWatchesTheFlameEarnsTheCleanestMetal() {
        for (final int layers : new int[] {1, FURNACE.layers()}) {
            final double[] early = mean(BurnTest::early, layers);
            final double[] orange = mean(r -> watcher(1000, 1090, 8, 5, r), layers);
            final double[] rough = mean(r -> watcher(985, 1120, 25, 50, r), layers);
            between(94, 100, early[0], "pulls before orange shows, " + layers + " layers");
            between(87, 95, orange[0], "pulls as orange shows, " + layers + " layers");
            between(75, 87, rough[0], "late and rough, " + layers + " layers");
            assertTrue(early[0] > orange[0] && orange[0] > rough[0]);
            assertEquals(0, early[1] + orange[1] + rough[1], "a smith who watches loses nothing");
        }
    }

    /** Better fuel burns steadier, and that is worth something to every smith who watches; the wildest still takes nobody's metal who does. */
    @Test
    void theSteadierTheFuelTheEasierTheFlameIsToHold() {
        assertTrue(STEADY < FAIR && FAIR < WILD);
        final List<Hire> smiths = List.of(BurnTest::early, r -> watcher(1000, 1090, 8, 5, r), r -> watcher(985, 1120, 25, 50, r));
        for (int i = 0; i < smiths.size(); i++) {
            final double[] steady = mean(smiths.get(i), FURNACE.layers(), STEADY);
            final double[] fair = mean(smiths.get(i), FURNACE.layers(), FAIR);
            final double[] wild = mean(smiths.get(i), FURNACE.layers(), WILD);
            assertTrue(steady[0] >= fair[0] + 0.5 && fair[0] >= wild[0] + 2, "smith " + i + ": " + steady[0] + " on charcoal, " + fair[0] + " on coal, " + wild[0] + " on the rest");
            assertTrue(steady[0] <= wild[0] + 15, "smith " + i + " gets nothing worth having from bad fuel: " + wild[0]);
            assertEquals(0, steady[1] + fair[1] + wild[1], "a smith who watches loses nothing");
        }
    }

    /** It drifts slowly enough to be answered, both ways, no further than its fuel says, and stands still while the charge rests. */
    @Test
    void anUnsteadyFlameDriftsAndDoesNotJump() {
        double low = 0;
        double high = 0;
        double sum = 0;
        for (int seed = 0; seed < 50; seed++) {
            double before = new Charge(4, 0, 0, 1, 1, 0, 0, seed).drift();
            for (int t = 2; t < 2000; t++) {
                final double is = new Charge(4, 0, 0, t, t / 2, t / 4, t - t / 2 - t / 4, seed).drift();
                assertTrue(Math.abs(is - before) <= 2.0 / 40 + 1e-9, "from " + before + " to " + is + " in a tick");
                low = Math.min(low, is);
                high = Math.max(high, is);
                sum += is;
                before = is;
            }
        }
        between(-1, -0.95, low, "the lowest");
        between(0.95, 1, high, "the highest");
        between(-0.05, 0.05, sum / 50 / 1998, "the mean");
        final Burn burn = new Burn(new Charge(4, 0, 0, 300, 300, 20, 0, 9), 100, 0, 0, 0, Burn.UNTOLD, PLENTY, WILD);
        final double alone = FURNACE.steady() + FURNACE.wander() * burn.charge().draught();
        assertEquals(alone + 100 + WILD * burn.charge().drift(), burn.flame(FURNACE, IRON), 1e-9);
        assertEquals(alone + 100 + STEADY * burn.charge().drift(), burn.fuelled(500, STEADY).flame(FURNACE, IRON), 1e-9, "as the next fuel catches");
        assertEquals(WILD, burn.pulled(FURNACE, IRON, true).burn().step(FURNACE, IRON).drift(), "a pull and a tick leave the fuel what it is");
        Burn rests = burn;
        for (int t = 0; t < 3000; t++) rests = rests.step(FURNACE, IRON);
        assertEquals(rests, rests.step(FURNACE, IRON), "at rest nothing moves");
    }

    /** Whatever a fuel's file says, a key held down at a furnace that takes the ore brings nothing of it: the flame drifts no lower than that needs. */
    @Test
    void noFuelIsTooWild() {
        final Bloomery barely = new Bloomery(880, 0, 0, 100, 290, 600, 12, 150, 4, 100, 1);
        // each layer that burns away leaves its flame far below the fire alone
        final Bloomery sinks = new Bloomery(880, 80, 0, 50, 400, 800, 12, 1500, 4, 100, 1);
        for (final Bloomery furnace : List.of(FURNACE, barely, sinks)) {
            assertTrue(furnace.suits(IRON), furnace.toString());
            for (final double drift : new double[] {0, STEADY, FAIR, WILD, 100, 300, 5000}) {
                for (int seed = 0; seed < 200; seed++) assertEquals(0, held(furnace, Charge.of(4, seed), drift).made(), furnace + " on a drift of " + drift + ", seed " + seed);
            }
        }
        // the shipped one has room for its own fuels: on the mean layer nothing holds them up
        assertEquals(FURNACE.steady() - WILD, FURNACE.alone(IRON, 0, -WILD), 1e-9);
        assertTrue(FURNACE.alone(IRON, 0, -5000) > FURNACE.steady() - 150);
    }

    /** What a key held down leaves of a charge. */
    private static Charge held(final Bloomery furnace, final Charge charge, final double drift) {
        Burn burn = Burn.lit(charge, PLENTY, drift);
        for (int t = 0; t < 60_000 && !burn.charge().over(); t++) burn = (t % 4 == 0 ? burn.pulled(furnace, IRON, true).burn() : burn).step(furnace, IRON);
        assertTrue(burn.charge().over(), furnace + " never came to an end: " + burn);
        return burn.charge();
    }

    @Test
    void noBlindBeatIsAsGoodAsEyes() {
        double best = 0;
        for (int beat = 60; beat <= 240; beat += 5) {
            final int ticks = beat;
            best = Math.max(best, mean(r -> (t, flame, last) -> t - last >= ticks, FURNACE.layers())[0]);
        }
        between(60, 80, best, "the best beat over a full charge");
    }

    @Test
    void aKeyHeldDownLosesEveryLayerAfterFairWarning() {
        for (final double drift : new double[] {STEADY, FAIR, WILD}) {
            for (int seed = 0; seed < BURNS; seed++) {
                final End end = smelted((t, flame, last) -> true, FURNACE.layers(), seed, drift);
                assertEquals(FURNACE.layers(), end.lost(), "charge " + seed + ", drifting by " + drift);
                assertTrue(end.soonest() >= IRON.grace(), "charge " + seed + " lost a layer " + end.soonest() + " ticks after the word");
            }
        }
        assertTrue(IRON.grace() >= 40, "two seconds to let go");
    }

    /** Played at random: only a pull ever takes a layer, whatever the flame does and however long nobody comes. */
    @Test
    void timeAloneTakesNoMetalAndComesToRest() {
        final Random random = new Random(5);
        for (int i = 0; i < 300; i++) {
            Burn burn = Burn.lit(Charge.of(1 + random.nextInt(4), random.nextLong()), random.nextInt(3000), WILD);
            for (int t = random.nextInt(1500); t > 0; t--) {
                if (random.nextInt(20) == 0) burn = burn.pulled(FURNACE, IRON, true).burn();
                burn = burn.step(FURNACE, IRON);
            }
            final int layers = burn.charge().layers();
            int steps = 0;
            for (Burn next = burn.step(FURNACE, IRON); !next.equals(burn); next = burn.step(FURNACE, IRON)) {
                burn = next;
                assertEquals(layers, burn.charge().layers(), "a layer went with nobody there");
                assertTrue(++steps < 5000, "it never comes to rest: " + burn);
            }
        }
    }

    @Test
    void leavingAFullBlastCostsPurityOnce() {
        for (int seed = 0; seed < BURNS; seed++) {
            Burn burn = Burn.lit(Charge.of(4, seed), PLENTY, STEADY);
            for (int t = 0; t < 1000 && burn.charge().right() < 100; t++) {
                if (burn.flame(FURNACE, IRON) < 1040) burn = burn.pulled(FURNACE, IRON, true).burn();
                burn = burn.step(FURNACE, IRON);
            }
            for (int t = 0; t < 200 && burn.extra() < FURNACE.most(); t++) burn = burn.step(FURNACE, IRON).pulled(FURNACE, IRON, true).burn();
            assertEquals(FURNACE.most(), burn.extra(), "not a full blast");
            final Charge left = burn.charge();
            for (int t = 0; t < 20 * 3600; t++) burn = burn.step(FURNACE, IRON);
            assertEquals(left.layers(), burn.charge().layers());
            assertTrue(burn.charge().dull() - left.dull() <= FURNACE.rest(), "slag went on forming while it rested");
            assertTrue(burn.charge().white() - left.white() <= 240, "it burnt on for " + (burn.charge().white() - left.white()) + " ticks");
            assertTrue(burn.resting(FURNACE, IRON));
        }
    }

    /** At white for a while, then told; the word goes as the flame leaves white. */
    @Test
    void theWordLapsesOnceTheFlameLeavesWhite() {
        Burn burn = Burn.lit(Charge.of(4, 3), PLENTY, STEADY);
        Pull pull = Pull.NOTHING;
        for (int t = 0; t < 1000 && pull != Pull.TOLD; t++) {
            final Burn.Pulled p = burn.pulled(FURNACE, IRON, true);
            pull = p.pull();
            burn = p.burn().step(FURNACE, IRON);
        }
        assertEquals(Pull.TOLD, pull);
        assertTrue(burn.burning(IRON) && burn.burnt() == IRON.burn().most(), "burning is shown before the word");
        while (burn.zone(FURNACE, IRON) == Zone.WHITE) burn = burn.step(FURNACE, IRON);
        assertEquals(Burn.UNTOLD, burn.step(FURNACE, IRON).told());
        assertTrue(burn.step(FURNACE, IRON).burnt() < burn.burnt(), "it recovers as it leaves white");
        for (int t = 0; t < 1000 && pull != Pull.BURNT_AWAY; t++) {
            final Burn.Pulled p = burn.pulled(FURNACE, IRON, true);
            if (p.pull() == Pull.BURNT_AWAY) assertTrue(burn.told() >= IRON.grace(), "the old word counted");
            pull = p.pull();
            burn = p.burn().step(FURNACE, IRON);
        }
        assertEquals(Pull.BURNT_AWAY, pull);
        assertEquals(3, burn.charge().layers(), "one layer, not more");
        assertEquals(Burn.UNTOLD, burn.told());
    }

    @Test
    void layersThatHaveFormedAreSafe() {
        final Burn hot = new Burn(new Charge(2, 2, 2, 50, 900, 0, 0, 1), FURNACE.most(), 0, 0, IRON.burn().most(), IRON.grace(), PLENTY, 0);
        final Burn.Pulled p = hot.pulled(FURNACE, IRON, true);
        assertEquals(Pull.BURNT_AWAY, p.pull());
        assertEquals(2, p.burn().charge().made());
        assertEquals(1, p.burn().charge().ore());
        assertTrue(p.burn().flame(FURNACE, IRON) < hot.flame(FURNACE, IRON), "the charge sinks, and the flame with it");
    }

    @Test
    void theLastLayerLeavesTheFlameAsItWas() {
        for (int seed = 0; seed < 50; seed++) {
            final Charge last = new Charge(1, 3, 3, IRON.forms() - 1, 1500, 0, 0, seed);
            final double alone = FURNACE.alone(IRON, last.draught(), 0);
            final Burn formed = new Burn(last, 1080 - alone, 0, 0, 0, Burn.UNTOLD, PLENTY, 0).step(FURNACE, IRON);
            assertTrue(formed.charge().over());
            between(1078, 1080, formed.flame(FURNACE, IRON), "the flame as the last layer formed");
            final Burn.Pulled burnt = new Burn(last, 1170 - alone, 0, 0, IRON.burn().most(), IRON.grace(), PLENTY, 0).pulled(FURNACE, IRON, true);
            assertEquals(Pull.BURNT_AWAY, burnt.pull());
            assertTrue(burnt.burn().charge().over() && burnt.burn().flame(FURNACE, IRON) >= 1170, "it sank as the last layer burnt away");
        }
        assertEquals(1149, IRON.kept(1300), "what is left is not as hot as metal that burns");
        assertEquals(1000, new Smelt(1000, 1000.5, 400, IRON.burn()).kept(1300), "a last colour of half a degree");
    }

    /** One smith told is not everyone told. */
    @Test
    void whoWasNotThereForTheWordHearsItFirst() {
        final Burn told = new Burn(Charge.of(4, 3), FURNACE.most(), 0, 0, IRON.burn().most(), IRON.grace(), PLENTY, 0);
        assertEquals(Pull.BURNT_AWAY, told.pulled(FURNACE, IRON, true).pull());
        final Burn.Pulled other = told.pulled(FURNACE, IRON, false);
        assertEquals(Pull.TOLD, other.pull());
        assertEquals(0, other.burn().told(), "the time after the word begins again for both");
        assertEquals(4, other.burn().charge().layers());
    }

    @Test
    void withoutFuelItWaits() {
        final Burn dry = new Burn(new Charge(3, 1, 1, 50, 450, 9, 4, 1), 200, 0, 0, 30, Burn.UNTOLD, 0, 0);
        assertTrue(dry.starved());
        assertEquals(Pull.STARVED, dry.pulled(FURNACE, IRON, true).pull());
        assertEquals(dry, dry.pulled(FURNACE, IRON, true).burn(), "a pull does nothing to it");
        final Burn later = dry.step(FURNACE, IRON);
        assertEquals(dry.charge(), later.charge(), "nothing counts");
        assertTrue(later.extra() < dry.extra() && later.burnt() < dry.burnt(), "it only sinks");
        assertNotEquals(dry.charge(), dry.fuelled(100, 0).step(FURNACE, IRON).charge(), "with fuel it goes on by itself");
    }

    @Test
    void itUsesFuelOnlyWhileItDoesSomething() {
        Burn burn = Burn.lit(Charge.of(1, 1), PLENTY, STEADY);
        for (int t = 0; t < 5000; t++) burn = burn.step(FURNACE, IRON);
        assertEquals(PLENTY - FURNACE.rest(), burn.fuel());
        assertTrue(burn.pulled(FURNACE, IRON, true).burn().step(FURNACE, IRON).fuel() < burn.fuel(), "a pull wakes it");
    }

    /** One layer takes 20 seconds of the right flame, and a charcoal burns for longer than that. */
    @Test
    void oneCharcoalLastsALayer() {
        assertTrue(FURNACE.worth(1600) >= IRON.forms());
        assertEquals(0, FURNACE.worth(0));
        assertEquals(1, FURNACE.worth(1), "what burns at all burns a tick");
    }

    @Test
    void theFireAloneFormsNoMetalHoweverHotAFileMakesIt() {
        final Bloomery hot = new Bloomery(5000, 500, 0, 100, 400, 300, 12, 150, 4, 100, 1);
        for (final double drift : new double[] {STEADY, WILD, 5000}) {
            for (int seed = 0; seed < 50; seed++) {
                Burn burn = Burn.lit(Charge.of(4, seed), PLENTY, drift);
                for (int t = 0; t < 2000; t++) burn = burn.step(hot, IRON);
                assertEquals(0, burn.charge().right() + burn.charge().white(), "on a drift of " + drift + ", seed " + seed);
            }
        }
    }

    @Test
    void aFurnaceThatNeverBurnsTheMetalDoesNotSuitIt() {
        assertTrue(FURNACE.suits(IRON));
        for (final Bloomery weak : List.of(
                new Bloomery(880, 80, 0, 100, 300, 300, 12, 150, 4, 100, 1),
                new Bloomery(880, 80, 0, 0, 400, 300, 12, 150, 4, 100, 1),
                new Bloomery(880, 80, 0, 10, 400, 300, 12, 150, 4, 100, 1),
                new Bloomery(880, 80, 0, 30, 400, 100, 12, 150, 4, 100, 1),
                new Bloomery(880, 80, 0, 100, 400, 120, 60, 150, 4, 100, 1),
                new Bloomery(880, 80, 0, 4, 400, 5000, 12, 150, 4, 100, 1),
                new Bloomery(880, 0, 0, 0, 400, 300, 12, 150, 4, 100, 1))) {
            assertFalse(weak.suits(IRON), "a key held down would bring good metal from " + weak);
        }
    }

    /** Whatever a furnace's file says: where it takes an ore, a key held down brings nothing of it. */
    @Test
    void aFurnaceThatTakesAnOreLosesItToAKeyHeldDown() {
        final Random random = new Random(11);
        int takes = 0;
        for (int i = 0; i < 300; i++) {
            final Bloomery any = new Bloomery(600 + 500 * random.nextDouble(), 200 * random.nextDouble(), 0, 300 * random.nextDouble() * random.nextDouble(), 100 + 900 * random.nextDouble(),
                    20 + 3000 * random.nextDouble() * random.nextDouble(), random.nextInt(i % 2 == 0 ? 16 : 60), 300 * random.nextDouble(), 4, 100, 1);
            if (!any.suits(IRON)) continue;
            takes++;
            for (int seed = 0; seed < 20; seed++) {
                final double drift = seed % 4 == 0 ? 0 : 400 * random.nextDouble();
                assertEquals(0, held(any, Charge.of(4, 1000L * i + seed), drift).made(), any + " on a drift of " + drift + " gave metal");
            }
        }
        between(50, 250, takes, "how many of 300 take it");
    }

    @Test
    void aChargeDrawsTheSameWhereverItIsLit() {
        final Charge half = new Charge(2, 2, 2, 50, 900, 100, 0, 77);
        assertEquals(half.draught(), Burn.lit(half, 5, STEADY).charge().draught());
        assertNotEquals(Charge.of(4, 77).draught(), half.draught(), "each layer draws its own way");
        double sum = 0;
        for (int seed = 0; seed < 2000; seed++) {
            final double d = Charge.of(4, seed).draught();
            between(-1, 1, d, "a draught");
            sum += d;
        }
        between(-0.05, 0.05, sum / 2000, "the mean draught");
    }

    @Test
    void purityCountsFromTheFirstMetal() {
        Burn burn = Burn.lit(Charge.of(1, 1), PLENTY, STEADY);
        for (int t = 0; t < 50; t++) burn = burn.step(FURNACE, IRON);
        assertEquals(0, burn.charge().dull(), "there is nothing to spoil yet");
        assertEquals(75, new Charge(0, 1, 1, 0, 300, 60, 40, 1).purity());
        assertEquals(0, Charge.of(4, 1).purity());
    }

    /** Until a stroke is over, another pull does nothing. */
    @Test
    void aStrokeTakesItsTime() {
        final Burn once = Burn.lit(Charge.of(1, 1), PLENTY, STEADY).pulled(FURNACE, IRON, true).burn();
        assertEquals(Pull.NOTHING, once.pulled(FURNACE, IRON, true).pull());
        assertEquals(once, once.pulled(FURNACE, IRON, true).burn());
        Burn burn = once;
        for (int t = 0; t < FURNACE.stroke(); t++) burn = burn.step(FURNACE, IRON);
        assertEquals(Pull.PULLED, burn.pulled(FURNACE, IRON, true).pull());
    }
}
