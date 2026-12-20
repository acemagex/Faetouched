package dev.acemagex.trellis.core.rules;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.core.rules.TileState.Top;
import org.junit.jupiter.api.Test;

/** The board generator (the contract's "The board generator"; the sketch's section 6). */
class GeneratorTest {

    private static final GardenData DATA = TestData.data();

    private static TileState[] board(final int tier, final long seed) {
        return BoardGenerator.generate(12, 12, tier, 20, 20, DATA, new Rng(seed));
    }

    private record Count(int small, int medium, int large, int shortGrass, int tallGrass, int obstacles, int rings, int tilled, int weeds) {
    }

    private static Count count(final TileState[] b) {
        int s = 0, m = 0, l = 0, sg = 0, tg = 0, o = 0, r = 0, t = 0, w = 0;
        for (final TileState x : b) {
            if (x.top() instanceof Top.Rock rock) {
                if (rock.size() == 1) s++;
                else if (rock.size() == 2) m++;
                else l++;
            }
            if (x.top() instanceof Top.Grass g) {
                if (g.tall()) tg++;
                else sg++;
            }
            if (x.top() instanceof Top.Obstacle) o++;
            if (x.ring()) r++;
            if (x.tilled()) t++;
            if (x.top() instanceof Top.Weed) w++;
        }
        return new Count(s, m, l, sg, tg, o, r, t, w);
    }

    @Test
    void theEdgeIsAlwaysEmptyUntilledSoil() {
        for (int tier = 1; tier <= 11; tier++) {
            final TileState[] b = board(tier, tier);
            for (int i = 0; i < b.length; i++) {
                final int x = i % 12;
                final int z = i / 12;
                final boolean edge = x == 0 || z == 0 || x == 11 || z == 11;
                assertEquals(edge, b[i].edge());
                if (edge) assertEquals(TileState.soil(true), b[i], "tier " + tier + " edge tile " + x + "," + z);
            }
        }
    }

    @Test
    void tierOneIsDirtTilledShareAndDecorativeObstaclesOnly() {
        final Count c = count(board(1, 7));
        assertEquals(0, c.small() + c.medium() + c.large() + c.shortGrass() + c.tallGrass() + c.rings() + c.weeds());
        assertEquals(4, c.obstacles(), "4% of 100");
        assertEquals(10, c.tilled(), "10% of 100");
    }

    @Test
    void eachMechanicAppearsExactlyAtItsTier() {
        final Count[] c = new Count[12];
        for (int tier = 1; tier <= 11; tier++) c[tier] = count(board(tier, 100 + tier));
        assertEquals(0, c[1].small());
        assertTrue(c[2].small() > 0 && c[2].rings() > 0, "small rocks and rings at 2");
        assertEquals(0, c[1].rings());
        assertEquals(0, c[2].medium());
        assertTrue(c[3].medium() > 0, "medium rocks at 3");
        assertEquals(0, c[3].shortGrass());
        assertTrue(c[4].shortGrass() > 0, "short grass at 4");
        assertEquals(0, c[4].weeds());
        assertTrue(c[5].weeds() > 0, "the initial weeds come with tier 5's mix");
        assertEquals(0, c[5].tallGrass() + c[5].large());
        assertTrue(c[6].tallGrass() > 0 && c[6].large() > 0, "tall grass and large rocks at 6");
        assertEquals(2, c[2].rings(), "one ring per 50 interior tiles");
        assertEquals(1, count(BoardGenerator.generate(6, 6, 2, 20, 20, DATA, new Rng(3))).rings(), "and at least one");
    }

    @Test
    void sharesHoldOverAThousandSeeds() {
        double small = 0, medium = 0, large = 0, grass = 0, tall = 0;
        for (int k = 0; k < 1000; k++) {
            final Count c = count(BoardGenerator.generate(22, 22, 11, 40, 40, DATA, new Rng(k)));
            small += c.small();
            medium += c.medium();
            large += c.large();
            grass += c.shortGrass() + c.tallGrass();
            tall += c.tallGrass();
        }
        // 400 interior tiles; a blocker is only skipped where it would cut a tile off
        assertEquals(32, small / 1000, 1.5);
        assertEquals(16, medium / 1000, 1);
        assertEquals(8, large / 1000, 0.5);
        assertEquals(80, grass / 1000, 0.01);
        assertEquals(27, tall / 1000, 0.01);
    }

    @Test
    void theCombinedDifficultyChangesNothingAndTheSeedDecidesAll() {
        final TileState[] a = BoardGenerator.generate(14, 14, 9, 18, 30, DATA, new Rng(5));
        final TileState[] b = BoardGenerator.generate(14, 14, 9, 31, 30, DATA, new Rng(5));
        assertArrayEquals(a, b);
        final TileState[] c = BoardGenerator.generate(14, 14, 9, 18, 30, DATA, new Rng(6));
        assertFalse(java.util.Arrays.equals(a, c));
    }

    @Test
    void everyOpenTileIsReachableAndObstaclesKeepOffTheOuterRing() {
        for (int k = 0; k < 300; k++) {
            final TileState[] b = BoardGenerator.generate(10, 10, 11, 40, 20, DATA, new Rng(k));
            assertTrue(BoardGenerator.allReachable(b, 10, 10), "seed " + k);
            for (int i = 0; i < b.length; i++) {
                final int x = i % 10;
                final int z = i / 10;
                if (x == 1 || z == 1 || x == 8 || z == 8) assertFalse(b[i].top() instanceof Top.Obstacle, "seed " + k);
            }
        }
    }

    @Test
    void openRoomForThePlotsAndNoBlockersOnASmallInterior() {
        // a 4 x 4 interior: 16 tiles, below any set's plot sum of 20, so no rock and no obstacle
        for (int k = 0; k < 100; k++) {
            final Count c = count(BoardGenerator.generate(6, 6, 11, 40, 20, DATA, new Rng(k)));
            assertEquals(0, c.small() + c.medium() + c.large() + c.obstacles());
        }
        // a 6 x 6 interior asked to keep 34 tiles open: at most 2 blockers
        for (int k = 0; k < 100; k++) {
            final TileState[] b = BoardGenerator.generate(8, 8, 11, 40, 34, DATA, new Rng(k));
            assertTrue(BoardGenerator.openInterior(b) >= 34);
        }
    }
}
