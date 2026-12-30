package dev.acemagex.heddle.zone;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.DisturbanceCause;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

/**
 * The held zone's watch without the game (Heddle 0.9.0, H2 after the author's rule of 2026-12-11): what is expected, one
 * notice per change, a position not yet seen taken as found, the holder's own expected change never a disturbance, the
 * watch's size limit, positions and indexes, and causes kept for a few ticks.
 */
class ZoneWatchTest {

    private static final BoundingBox PLOT = new BoundingBox(10, 64, -5, 14, 65, -1);   // 5 x 2 x 5

    @Test
    void indexesAndPositionsRoundTrip() {
        final WatchGrid<String> g = new WatchGrid<>(PLOT);
        assertEquals(50, g.size());
        for (int i = 0; i < g.size(); i++) {
            final int[] p = g.at(i);
            assertEquals(i, g.index(p[0], p[1], p[2]), "index of " + p[0] + " " + p[1] + " " + p[2]);
        }
        assertArrayEquals(new int[] { 10, 64, -5 }, g.at(0));
        assertArrayEquals(new int[] { 14, 65, -1 }, g.at(49));
    }

    @Test
    void oneChangeGivesOneNotice() {
        final WatchGrid<String> g = new WatchGrid<>(PLOT);
        g.expect(0, "grass");
        assertNull(g.compare(0, "grass"), "nothing changed");
        assertEquals("grass", g.compare(0, "dirt"), "a change: the state expected before");
        assertNull(g.compare(0, "dirt"), "the same change found again (by the check after the event): no second notice");
        assertEquals("dirt", g.compare(0, "air"), "a further change is a new notice");
    }

    @Test
    void aPositionNotYetSeenIsTakenAsFound() {
        final WatchGrid<String> g = new WatchGrid<>(PLOT);
        assertNull(g.compare(7, "stone"), "its chunk was not loaded at the start: no notice when first seen");
        assertEquals("stone", g.expected(7));
        assertEquals("stone", g.compare(7, "air"));
    }

    @Test
    void theHoldersOwnChangeIsNeverADisturbance() {
        final WatchGrid<String> g = new WatchGrid<>(PLOT);
        g.expect(3, "dirt");
        g.expect(3, "farmland");                          // the holder tills, saying so first
        assertNull(g.compare(3, "farmland"), "a change to what the holder expects is no disturbance");
    }

    @Test
    void aWatchHasALimit() {
        new WatchGrid<String>(new BoundingBox(0, 0, 0, 63, 15, 63));
        assertThrows(IllegalArgumentException.class, () -> new WatchGrid<String>(new BoundingBox(0, 0, 0, 63, 16, 63)), "64 x 17 x 64 is over the limit");
    }

    @Test
    void theCheckBudgetIsSharedInTurn() {
        assertArrayEquals(new int[] { 50, 50, 50 }, ZoneWatchesImpl.turn(new int[] { 50, 50, 50 }, 0, -1, 1024).share(), "small watches each get all they need, once");
        assertArrayEquals(new int[] { 0, 1024, 0 }, ZoneWatchesImpl.turn(new int[] { 65536, 65536, 65536 }, 1, -1, 1024).share(), "the budget is spent once in all, by the watch whose turn it is");
        assertArrayEquals(new int[] { 0, 0 }, ZoneWatchesImpl.turn(new int[] { 0, 0 }, 0, -1, 1024).share(), "a stopped watch takes nothing");
        // over ticks: each watch keeps its turn until it has been through its box once, then passes it on
        final int[] sizes = { 2048, 2048, 100 };
        final int[] total = new int[3];
        int next = 0;
        int left = -1;
        for (int tick = 0; tick < 5; tick++) {
            final ZoneWatchesImpl.Turn t = ZoneWatchesImpl.turn(sizes, next, left, 1024);
            for (int i = 0; i < 3; i++) total[i] += t.share()[i];
            next = t.next();
            left = t.left();
        }
        assertArrayEquals(new int[] { 2048 + 924, 2048, 100 }, total, "in five ticks: the first watch through once, the second through once, the third, then the first again");
        assertEquals(0, next, "the first watch has the turn");
        assertEquals(2048 - 924, left, "with what is left of its pass");
    }

    @Test
    void causesAreKeptForAFewTicks() {
        final CauseBook b = new CauseBook();
        b.note(42L, DisturbanceCause.PLAYER, "player", 101);
        assertEquals(DisturbanceCause.PLAYER, b.at(42L, 100).cause());
        assertEquals(DisturbanceCause.PLAYER, b.at(42L, 101).cause(), "still there on its last tick");
        assertNull(b.at(42L, 102), "gone after");
        assertNull(b.at(43L, 100), "only at its position");
        b.note(42L, DisturbanceCause.EXPLOSION, null, 200);
        assertEquals(DisturbanceCause.EXPLOSION, b.at(42L, 150).cause(), "a later note replaces an earlier one");
        b.note(7L, DisturbanceCause.MOB, "sheep", 50);
        b.expire(100);
        assertEquals(1, b.size(), "expired notes are dropped");
    }

    @Test
    void aMobsGuessNeverReplacesAnotherNote() {   // 0.11.0, suite/heddle/docs/zone-watches-and-input.md
        final CauseBook b = new CauseBook();
        b.noteKey(42L, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heddle", "test_h22"), null, 105);
        assertFalse(b.guessMob(42L, "villager", 102, 100), "a mod's live key is kept");
        assertEquals(DisturbanceCause.OTHER, b.at(42L, 101).cause());
        assertEquals("heddle:test_h22", String.valueOf(b.at(42L, 101).key()));
        b.note(43L, DisturbanceCause.PLAYER, "player", 105);
        assertFalse(b.guessMob(43L, "villager", 102, 100), "a seen cause is kept");
        assertTrue(b.guessMob(44L, "villager", 102, 100), "with nothing else there, the guess is noted");
        assertTrue(b.guessMob(44L, "villager", 103, 101), "a guess replaces a guess");
        b.note(44L, DisturbanceCause.PISTON, null, 104);
        assertEquals(DisturbanceCause.PISTON, b.at(44L, 101).cause(), "a seen cause replaces a guess");
        b.note(45L, DisturbanceCause.PLAYER, null, 99);
        assertTrue(b.guessMob(45L, "villager", 102, 100), "an expired note does not keep a guess out");
    }

    @Test
    void aPlantGrowingDropsTheGuessForTheTick() {   // 0.11.0, suite/heddle/docs/zone-watches-and-input.md
        final CauseBook b = new CauseBook();
        assertTrue(b.guessMob(42L, "villager", 102, 100));
        b.growing(42L, 101);
        assertNull(b.at(42L, 101), "the guess is dropped where a plant grows");
        assertFalse(b.guessMob(42L, "villager", 103, 101), "and kept out until the tick ends");
        b.note(43L, DisturbanceCause.PLAYER, null, 105);
        b.growing(43L, 101);
        assertEquals(DisturbanceCause.PLAYER, b.at(43L, 101).cause(), "a seen cause stays");
        b.expire(102);
        assertTrue(b.guessMob(42L, "villager", 104, 102), "the next tick a guess is noted again");
    }

    @Test
    void theGrowthBoxReachesWhereEachPlantChanges() {   // 0.11.0, suite/heddle/docs/zone-watches-and-input.md (the analyst's finding 6)
        final net.minecraft.core.BlockPos p = new net.minecraft.core.BlockPos(5, 70, -3);
        final java.util.Set<Long> box = new java.util.HashSet<>();
        for (final long l : ZoneWatchesImpl.growthBox(p.asLong())) box.add(l);
        assertEquals(36, box.size(), "x and z -1 to +1, y -2 to +1, no repeats");
        assertTrue(box.contains(p.asLong()), "a crop: Pre where it grows");
        assertTrue(box.contains(p.above().asLong()), "sugar cane and bamboo: the new block above");
        assertTrue(box.contains(p.below().asLong()), "a cactus or chorus flower: Pre above, its own block below changes");
        assertTrue(box.contains(p.below(2).asLong()), "bamboo: two below change too");
        assertTrue(box.contains(p.east().asLong()) && box.contains(p.north().asLong()), "a stem's fruit lands beside it");
        assertFalse(box.contains(p.above(2).asLong()), "two above is out");
        assertFalse(box.contains(p.east(2).asLong()), "two aside is out");
    }

    @Test
    void stillAndFlowingOfOneFluidAreNoFluidComingIn() {   // 0.11.0, suite/heddle/docs/zone-watches-and-input.md
        assertTrue(ZoneWatchesImpl.fluidCameIn(true, false), "another fluid came in");
        assertFalse(ZoneWatchesImpl.fluidCameIn(true, true), "the same fluid (a source forming, water flowing): no");
        assertFalse(ZoneWatchesImpl.fluidCameIn(false, false), "no fluid now: no");
    }
}
