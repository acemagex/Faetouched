package dev.acemagex.instinct.way;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import java.util.Map;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** Whether a place would do for a guardian, on drawn land. */
class JudgeTest {
    private static final int GROUND = 60;
    private static final int HOME = 48;
    private static final double RADIUS = 20;
    private static final Body LESHY = Bodies.trial();
    private static final Body MAN = Bodies.humanoid();
    private static final Judge.Grown BARE = (x, y, z) -> false;

    /** Flat land with something on it or in it; 9 for what the land has there without that. */
    private static Lands.Drawn flat(final Lands.Drawn more) {
        return (x, y, z) -> {
            final int is = more.at(x, y, z);
            return is != 9 ? is : y < GROUND ? Floors.SOLID : Lands.AIR;
        };
    }

    private static Area area(final Lands.Drawn land, final double y) {
        final Surface s = new Surface(HOME, HOME, RADIUS, null);
        while (s.unread() > 0) {
            s.more(new Surface.Land() {
                @Override
                public boolean ready(final int cx, final int cz) {
                    return true;
                }

                @Override
                public int top(final int x, final int z) {
                    int top = 127;
                    while (top > 0 && land.at(x, top - 1, z) == Lands.AIR) top--;
                    return top;
                }
            });
        }
        return new Area(HOME, y, HOME, RADIUS, 15, Double.NaN).on(s);
    }

    /** Works on it in small pieces, and gives it each cube as it asks for that. */
    private static Judge.Verdict judged(final Lands.Drawn land, final Body body) {
        return judged(land, body, BARE);
    }

    private static Judge.Verdict judged(final Lands.Drawn land, final Body body, final Judge.Grown grown) {
        final Judge j = new Judge(body, area(land, GROUND), HOME, GROUND, HOME, 3.5, grown);
        for (int calls = 0; calls < 1_000_000; calls++) {
            switch (j.work(20)) {
                case WANTS -> {
                    final int[] at = j.wants();
                    j.land().set(at[0], at[1], at[2], Lands.cube(land, at[0], at[1], at[2]));
                }
                case DONE -> {
                    return j.verdict();
                }
                default -> {
                }
            }
        }
        throw new AssertionError("it never ends");
    }

    @Test
    void openLandIsGood() {
        for (final Body b : new Body[] {LESHY, MAN}) {
            final Judge.Verdict v = judged(flat((x, y, z) -> 9), b);
            assertTrue(v.whole());
            assertEquals(Math.PI * RADIUS * RADIUS, v.ground(), 60);
            assertTrue(v.share() > 0.95 && v.share() <= 1, b.name + " reaches " + v.share());
            assertEquals(0, v.perches().blocks() + v.treetops().blocks() + v.holes().blocks());
            assertEquals(0, v.pits().blocks());
            assertNull(v.perches().at());
        }
    }

    /** A rock with a passage through it, two high and one wide, that a player fits into and a Leshy does not. It lies off the rim: there a player may come from outside at any height. */
    private static final Lands.Drawn PASSAGE = flat((x, y, z) -> {
        if (x < 53 || x >= 63 || z < 43 || z >= 53 || y < GROUND || y >= GROUND + 9) return 9;
        return z == 48 && y < GROUND + 2 ? Lands.AIR : Floors.SOLID;
    });

    @Test
    void itSaysWhereAPlayerIsOutOfReach() {
        final Judge.Verdict v = judged(PASSAGE, LESHY);
        assertTrue(v.perches().blocks() >= 4 && v.perches().blocks() <= 6, "of ten blocks of passage: " + v.perches().blocks());
        assertEquals(0, v.holes().blocks(), "it is as high as they are");
        assertEquals(48, v.perches().at()[2]);
        assertEquals(GROUND, v.perches().at()[1]);
        assertEquals(0, v.pits().blocks());
        assertEquals(0, judged(PASSAGE, MAN).perches().blocks(), "who fits in there reaches them");
    }

    @Test
    void treetopsAreCountedApart() {
        // a block eight high, and up through it a slot one wide with steps in it
        final Lands.Drawn steps = flat((x, y, z) -> {
            if (y < GROUND || y >= GROUND + 8) return 9;
            final boolean there = x >= 50 && x < 63 && z >= 43 && z < 54 && (z != 48 || y - GROUND <= x - 50);
            return there ? Floors.SOLID : Lands.AIR;
        });
        final Judge.Verdict rock = judged(steps, LESHY);
        assertTrue(rock.perches().blocks() >= 100, "on a roof of 143 blocks: " + rock.perches().blocks());
        assertEquals(0, rock.treetops().blocks());
        final Judge.Verdict tree = judged(steps, LESHY, (x, y, z) -> y >= GROUND);
        assertEquals(rock.perches().blocks(), tree.treetops().blocks());
        assertEquals(0, tree.perches().blocks());
    }

    @Test
    void whoIsInACreviceIsInAHole() {
        // one wide and four deep, with steps out of it at one end: a player comes and goes, a Leshy does not fit
        final Lands.Drawn crevice = flat((x, y, z) -> z == 48 && x >= 52 && x < 62 && y < GROUND && y >= GROUND - Math.min(4, x - 51) ? Lands.AIR : 9);
        final Judge.Verdict v = judged(crevice, LESHY);
        assertEquals(0, v.perches().blocks());
        assertTrue(v.holes().blocks() >= 7 && v.holes().blocks() <= 9, "of ten blocks of crevice: " + v.holes().blocks());
        assertEquals(48, v.holes().at()[2]);
        assertEquals(0, v.pits().blocks(), "there are steps");
        assertEquals(0, judged(crevice, MAN).holes().blocks(), "who fits in there reaches them");
    }

    @Test
    void itSaysWhereAPlayerCannotClimbOut() {
        final Lands.Drawn pit = flat((x, y, z) -> x >= 54 && x < 59 && z >= 46 && z < 51 && y >= GROUND - 3 && y < GROUND ? Lands.AIR : 9);
        final Judge.Verdict v = judged(pit, LESHY);
        assertEquals(25, v.pits().blocks());
        assertEquals(GROUND - 3, v.pits().at()[1]);
        final Lands.Drawn steps = flat((x, y, z) -> x >= 54 && x < 59 && z >= 46 && z < 51 && y >= GROUND - 3 + Math.max(0, x - 56) && y < GROUND ? Lands.AIR : 9);
        assertEquals(0, judged(steps, LESHY).pits().blocks(), "with steps in it one can");
    }

    @Test
    void whatItCannotComeBackFromIsNotItsGround() {
        // round its home a terrace three high, from which it drops and never comes up again
        final Lands.Drawn terrace = flat((x, y, z) -> Math.max(Math.abs(x - HOME), Math.abs(z - HOME)) < 8 || y < GROUND - 3 ? 9 : Lands.AIR);
        final Judge.Verdict v = judged(terrace, MAN);
        assertTrue(v.reached() <= 256 && v.reached() > 200, "the terrace alone: " + v.reached());
        assertTrue(v.share() < 0.3);
        assertTrue(judged(terrace, LESHY).share() > 0.9, "who climbs three blocks comes back");
    }

    @Test
    void landThatIsNotLoadedGivesNoWord() {
        final Judge j = new Judge(MAN, area(flat((x, y, z) -> 9), GROUND), HOME, GROUND, HOME, 3.5, BARE);
        final Lands.Drawn land = flat((x, y, z) -> 9);
        while (j.work(Integer.MAX_VALUE) == Search.Now.WANTS) {
            final int[] at = j.wants();
            j.land().set(at[0], at[1], at[2], at[0] >= 4 ? Floors.Cube.GONE : Lands.cube(land, at[0], at[1], at[2]));
        }
        assertFalse(j.verdict().whole());
    }

    /** The highest that a box stands on: one in the middle of a block on that alone, one between four on all of them. */
    private static int under(final Lands.Heights high, final int px, final int pz, final double off) {
        int y = high.at(px, pz);
        for (int i = 1; off == 0 && i < 4; i++) y = Math.max(y, high.at(px - (i & 1), pz - (i >> 1)));
        return y;
    }

    @Test
    void itComesWhereverASearchInPlayFindsAWay() {
        int ways = 0;
        int none = 0;
        int more = 0;
        for (final Map.Entry<String, IntFunction<Lands.Heights>> kind : Lands.trial().entrySet()) {
            for (int seed = 1; seed <= 6; seed++) {
                final Body body = seed % 2 == 0 ? MAN : LESHY; // who climbs comes nearly everywhere
                final Lands.Heights high = kind.getValue().apply(seed);
                final Lands.Drawn drawn = Lands.drawn(high);
                final Floors map = Lands.floors(drawn, Lands.WIDE, 128, Lands.WIDE);
                final double off = body == MAN ? 0.5 : 0;
                final int y = under(high, HOME, HOME, off);
                final Area area = area(drawn, y);
                final Flood f = new Flood(map, body, area, area);
                assertEquals(off, f.here.middle(0));
                f.begins(HOME + off, y, HOME + off, true);
                while (!f.done()) assertTrue(f.sweep.wants < 0, "all of the land is there");
                final Area within = area.inside(3);
                for (int k = 0; k < 40; k++) {
                    final int px = HOME + (k * 7919 + seed * 31) % 31 - 15;
                    final int pz = HOME + (k * 104729 + seed * 17) % 31 - 15;
                    final int ground = under(high, px, pz, off);
                    if (!within.holds(px, ground, pz)) continue;
                    final boolean comes = f.cameBy(px, ground * Floors.BLOCK, pz) >= 0;
                    final Search s = new Search(map, body, new Search.Ask(HOME + off, y, HOME + off, px + off, ground, pz + off, 0.1, null, null, 1_000_000).in(area));
                    s.work(Integer.MAX_VALUE);
                    final Route r = s.route();
                    assertNotNull(r);
                    assertTrue(comes || !r.found(), body.name + ", " + kind.getKey() + " " + seed + ", to " + px + " " + ground + " " + pz + ": only the search finds a way");
                    if (r.found()) ways++;
                    else none++;
                    if (comes && !r.found()) more++;
                }
            }
        }
        assertTrue(ways > 100 && none > 10 && more <= ways / 100, ways + " ways, " + none + " times none, and " + more + " of those the judge comes to");
    }
}
