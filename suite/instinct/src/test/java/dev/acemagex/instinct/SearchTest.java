package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.tool.WayTrial;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Here;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Line;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Way;
import dev.acemagex.instinct.way.Ways;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;
import org.junit.jupiter.api.Test;

/** Looking for a way over small drawn lands: each way of going, each limit of a body, and each reason why there is none. */
class SearchTest {
    /** All lands here are 48 blocks wide with their ground up to 20, so a body stands at y 20. */
    private static final int WIDE = 48;
    private static final int GROUND = 20;
    private static final Body MAN = Bodies.humanoid();
    private static final Body LESHY = Bodies.trial();

    /** Flat ground, and on it (or in place of it) what {@code more} says: a kind, AIR, or 9 for "as it was". */
    static Lands.Drawn flat(final Lands.Drawn more) {
        return (x, y, z) -> {
            final int m = more.at(x, y, z);
            return m != 9 ? m : y < GROUND ? Floors.SOLID : Lands.AIR;
        };
    }

    static Floors map(final Lands.Drawn land) {
        return Lands.floors(land, WIDE, 48, WIDE);
    }

    private static Search.Ask ask(final double x0, final double z0, final double x1, final double z1) {
        return new Search.Ask(x0, GROUND, z0, x1, GROUND, z1);
    }

    private static Route find(final Lands.Drawn land, final Body body, final Search.Ask ask) {
        final Search s = new Search(map(land), body, ask);
        assertEquals(Search.Now.DONE, s.work(Integer.MAX_VALUE));
        return s.route();
    }

    private static Route find(final Lands.Drawn land, final Body body) {
        return find(land, body, ask(8, 24, 40, 24));
    }

    private static List<String> ways(final Route r) {
        return r.legs().stream().map(l -> l.way().name).distinct().toList();
    }

    private static final Lands.Drawn OPEN = flat((x, y, z) -> 9);

    /** A wall across the land between x 23 and 26, but for what {@code gap} leaves open. */
    private static Lands.Drawn wall(final int high, final Lands.Heights gap) {
        return flat((x, y, z) -> x >= 23 && x < 26 && y >= GROUND && y < GROUND + high && gap.at(x, z) == 0 ? Floors.SOLID : 9);
    }

    private static final Lands.Heights NO_GAP = (x, z) -> 0;

    // ---- on foot ----

    @Test
    void overOpenGroundItGoesStraight() {
        final Route r = find(OPEN, LESHY, ask(8, 10, 40, 33));
        assertTrue(r.found());
        assertEquals(1, r.legs().size(), r.legs().toString());
        assertEquals(Math.hypot(32, 23) / 0.3502, r.ticks(), 3);
        assertEquals(0.3502, r.legs().get(0).pace());
    }

    @Test
    void itGoesRoundAWall() {
        final Route r = find(wall(5, (x, z) -> z > 40 ? 1 : 0), LESHY);
        assertTrue(r.found());
        assertTrue(r.legs().stream().anyMatch(l -> l.z1() >= 41.95), r.legs().toString());
        assertEquals(List.of("walk"), ways(r));
        r.legs().forEach(l -> SweptBy.free(wall(5, (x, z) -> z > 40 ? 1 : 0), LESHY, l));
    }

    @Test
    void aGapMustBeAsWideAsItsBody() {
        final Lands.Drawn one = wall(5, (x, z) -> z == 30 ? 1 : 0);
        assertTrue(find(one, MAN).found());
        assertEquals(Route.Why.TOO_FAR, find(one, LESHY).why(), "it looked to the edge of its map");
        assertTrue(find(wall(5, (x, z) -> z == 30 || z == 31 ? 1 : 0), LESHY).found());
    }

    @Test
    void itTakesABlockInItsStrideAndNoMore() {
        assertEquals(List.of("walk"), ways(find(wall(1, NO_GAP), MAN)));
        assertFalse(find(wall(2, NO_GAP), MAN).found());
    }

    @Test
    void aSlabIsAHalfStepAndAFenceIsNone() {
        final Body low = Body.walker("low", 0.6).pace("walk", 0.1, 1.8).step(0.6).drop(0).done();
        assertFalse(find(wall(1, NO_GAP), low).found(), "a whole block is too high for it");
        final Floors f = map(OPEN);
        for (int cz = 0; cz < 3; cz++) { // two rows of half slabs across, then a whole block behind them: a stair
            final Floors.Maker m = new Floors.Maker();
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                m.add(x, z, 0, 4 * 16, Floors.SOLID);
                if (x == 6 || x == 9) m.add(x, z, 4 * 16, 4 * 16 + 8, Floors.SOLID);
                if (x == 7 || x == 8) m.add(x, z, 4 * 16, 5 * 16, Floors.SOLID);
            }
            f.set(1, 1, cz, m.done());
        }
        final Search s = new Search(f, low, ask(8.5, 24.5, 40.5, 24.5));
        s.work(Integer.MAX_VALUE);
        assertTrue(s.route().found());
        for (int cz = 0; cz < 3; cz++) { // a fence in place of it, half a block higher than a block
            final Floors.Maker m = new Floors.Maker();
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                m.add(x, z, 0, 4 * 16, Floors.SOLID);
                if (x == 7) m.add(x, z, 4 * 16, 4 * 16 + 24, Floors.SOLID, 6, 0, 10, 16);
            }
            f.set(1, 1, cz, m.done());
        }
        final Search over = new Search(f, MAN, ask(8.5, 24.5, 40.5, 24.5));
        over.work(Integer.MAX_VALUE);
        assertFalse(over.route().found());
    }

    @Test
    void besideAThinPostThereIsRoom() {
        // a corridor one wide with a post in its corner: whole columns say it is shut, its real shape does not
        final Floors f = map(wall(5, (x, z) -> z == 24 ? 1 : 0));
        final Floors.Maker m = new Floors.Maker();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            m.add(x, z, 0, 4 * 16, Floors.SOLID);
            if (x >= 7 && x < 10 && z != 8) m.add(x, z, 4 * 16, 9 * 16, Floors.SOLID);
            if (x == 8 && z == 8) m.add(x, z, 4 * 16, 6 * 16, Floors.SOLID, 0, 0, 2, 2);
        }
        f.set(1, 1, 1, m.done());
        final Search s = new Search(f, MAN, ask(8.5, 24.5, 40.5, 24.5));
        s.work(Integer.MAX_VALUE);
        assertTrue(s.route().found());
    }

    @Test
    void itBendsDownUnderALowRoof() {
        final Body crawls = Body.walker("crawls", 0.6).pace("crawl", 0.03, 0.9).pace("walk", 0.1, 1.8).done();
        final Lands.Drawn shut = flat((x, y, z) -> x >= 20 && x < 30 && y >= GROUND + 1 && y < GROUND + 9 ? Floors.SOLID : 9);
        final Body upright = Body.walker("upright", 0.6).pace("walk", 0.1, 1.8).drop(0).done();
        assertFalse(find(shut, upright).found());
        final Route r = find(shut, crawls);
        assertTrue(r.found());
        assertTrue(r.legs().stream().anyMatch(l -> l.pace() == 0.03 && l.room() == 1), r.legs().toString());
        assertTrue(r.legs().stream().anyMatch(l -> l.pace() == 0.1), "and upright in the open");
        assertTrue(r.ticks() > 10 / 0.03);
    }

    @Test
    void itStepsOffAnEdgeAsDeepAsItMayAndNotDeeper() {
        final Lands.Drawn three = flat((x, y, z) -> x >= 24 && y >= GROUND - 3 ? Lands.AIR : 9);
        final Search.Ask down = new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND - 3, 24.5);
        assertEquals(List.of("walk", "drop"), ways(find(three, MAN, down)));
        assertFalse(find(flat((x, y, z) -> x >= 24 && y >= GROUND - 4 ? Lands.AIR : 9), MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND - 4, 24.5)).found());
        assertFalse(find(three, MAN, new Search.Ask(40.5, GROUND - 3, 24.5, 8.5, GROUND, 24.5)).found(), "but not up again");
    }

    // ---- water and what harms ----

    private static Lands.Drawn river(final int deep) {
        return flat((x, y, z) -> x < 20 || x >= 26 ? 9 : y < GROUND - deep ? Floors.SOLID : y < GROUND ? Floors.WATER : 9);
    }

    @Test
    void itWadesAsDeepAsItMayAtAnEasierPace() {
        final Route r = find(river(1), MAN);
        assertTrue(ways(r).contains("wade"), r.legs().toString());
        final Leg wet = r.legs().stream().filter(l -> l.way().name.equals("wade")).findFirst().orElseThrow();
        assertEquals(0.1, wet.pace(), 1e-9);
        assertFalse(find(river(2), MAN).found(), "deeper than half its height, and it does not swim");
        assertFalse(find(river(1), MAN, new Search.Ask(8, GROUND, 24, 40, GROUND, 24, 0.75, Set.of("walk"), null, 20000)).found(), "and only where wading is allowed");
        // a bed that goes down and up by a block at a time, so that nothing but the depth keeps it out
        final Lands.Drawn shelving = (x, y, z) -> x >= 21 && x < 25 ? river(2).at(x, y, z) : river(1).at(x, y, z);
        assertFalse(find(shelving, MAN).found());
        assertTrue(find(shelving, Body.walker("tall", 0.6).pace("walk", 0.1, 1.95).wade(2).done()).found());
    }

    /** Water so many blocks deep in each column, 0 for dry land. */
    private static Lands.Drawn lake(final Lands.Heights deep) {
        return flat((x, y, z) -> deep.at(x, z) == 0 || y >= GROUND ? 9 : y < GROUND - deep.at(x, z) ? Floors.SOLID : Floors.WATER);
    }

    /** A lake from x 12 on, three deep but for a step at each of its shores. */
    private static int shelving(final int x, final int until) {
        return x < 12 || x >= until ? 0 : Math.min(3, Math.min(x - 11, until - x));
    }

    /** From the bottom of such a lake. */
    private static Route out(final Lands.Drawn land, final Body body, final double x0, final double z0, final double x1, final double z1) {
        int y = GROUND;
        while (land.at((int) x0, y - 1, (int) z0) != Floors.SOLID) y--;
        return find(land, body, new Search.Ask(x0, y, z0, x1, GROUND, z1));
    }

    /** Blocks of it with more than one block of water over them. */
    private static double under(final Route r) {
        return r.legs().stream().mapToDouble(l -> l.far() * java.util.Arrays.stream(l.under()).filter(u -> u < (GROUND - 1) * 16).count() / l.under().length).sum();
    }

    private static Leg last(final Route r) {
        return r.legs().get(r.legs().size() - 1);
    }

    @Test
    void whoWasPushedIntoDeepWaterComesOutByTheNearestShore() {
        // across the lake is nearest, but it goes back three blocks and round it on dry land
        final Route round = out(lake((x, z) -> z < 8 ? 0 : shelving(x, 30)), MAN, 16.5, 24.5, 44.5, 24.5);
        assertTrue(round.found() && round.adrift(), round.why().toString());
        assertTrue(under(round) < 5, "it goes " + under(round) + " blocks under water: " + round.legs());
        // no way round: it crosses that much, for there is no other way
        final Route over = out(lake((x, z) -> shelving(x, 26)), MAN, 16.5, 24.5, 44.5, 24.5);
        assertTrue(over.found(), over.why().toString());
        // but not so far that it would drown: out of the water first, on the side where it fell in
        final Route wide = out(lake((x, z) -> shelving(x, 44)), MAN, 16.5, 24.5, 46.5, 24.5);
        assertFalse(wide.found());
        assertTrue(wide.adrift() && last(wide).x1() < 12 && last(wide).y1() == GROUND, wide.legs().toString());
    }

    @Test
    void noWayEndsInDeepWater() {
        final Lands.Drawn lake = lake((x, z) -> shelving(x, 40));
        for (final double y : new double[] {GROUND, GROUND - 3}) { // whom it hunts swims, or stands on the bottom
            final Route r = find(lake, MAN, new Search.Ask(16.5, GROUND - 3, 24.5, 26.5, y, 24.5));
            assertFalse(r.found());
            assertTrue(last(r).x1() < 12, r.legs().toString());
        }
        final Route shore = find(lake, MAN, ask(8.5, 24.5, 26.5, 24.5));
        assertFalse(shore.found() || shore.adrift());
        assertTrue(under(shore) == 0 && last(shore).x1() < 13, "from dry land it goes no deeper than it wades: " + shore.legs());
    }

    @Test
    void howDeepWaterIsTheSearchAloneSays() {
        // the game's water in a whole block is 0.889 high, which this one wades; here it counts as a whole one, which it does not
        final Body body = Body.walker("a little too low", 0.6).pace("walk", 0.1, 1.7).done();
        final Lands.Drawn shelf = lake((x, z) -> x < 12 ? 0 : x < 20 ? 1 : x < 21 ? 2 : 3);
        assertTrue(out(shelf, body, 17.5, 24.5, 4.5, 24.5).found(), "out over a shelf that is eight wide");
        assertTrue(out(shelf, body, 24.5, 24.5, 4.5, 24.5).found(), "and from beyond it");
        assertTrue(out(shelf, Body.walker("dry", 0.6).pace("walk", 0.1, 1.95).wade(0).done(), 17.5, 24.5, 4.5, 24.5).found(), "one that never goes into water comes out of it all the same");
    }

    @Test
    void aShoalInTheMiddleOfALakeIsNoPlaceToStay() {
        final Lands.Heights shoal = (x, z) -> x >= 20 && x < 22 && z >= 23 && z < 26 ? 1 : shelving(x, 48);
        final Route off = out(lake(shoal), MAN, 21.5, 24.5, 4.5, 24.5);
        assertTrue(off.found() && off.adrift(), "from the shoal, which is no deeper than it wades: " + off.why());
        final Route past = out(lake(shoal), MAN, 24.5, 24.5, 4.5, 24.5);
        assertTrue(past.found(), "and it does not end there on its way to the shore: " + past.why());
        // nobody to go to: ashore all the same, for from there it can go on
        final Route dry = out(lake(shoal), MAN, 21.5, 24.5, 40.5, 24.5);
        assertTrue(!dry.found() && dry.adrift() && last(dry).x1() < 12, dry.legs().toString());
        // who leaps may leap to the shore, but not into deep water
        final Body leaps = Body.walker("leaps", 0.6).pace("run", 0.2, 1.95).way(new Ways.Leap(1, 8, 4, 4, 0, 1.95, (far, up) -> 5)).done();
        for (final int far : new int[] {6, 14}) {
            final Route r = out(lake((x, z) -> x >= 25 ? 2 : x >= 23 ? 1 : x < 24 - far ? 0 : Math.min(5, x - 23 + far)), leaps, 23.5, 24.5, 4.5, 24.5);
            assertEquals(far == 6, r.found(), r.legs().toString());
        }
        // no shore near enough: it stays, and does not wander about on the bottom
        final Route far = out(lake((x, z) -> x >= 23 && x < 25 && z >= 23 && z < 26 ? 1 : 3), MAN, 24.5, 24.5, 4.5, 24.5);
        assertTrue(!far.found() && !far.adrift() && under(far) == 0, far.legs().toString());
    }

    // ---- along the bottom ----

    /** One that goes through deep water of itself, where a block counts so many times as much as in shallow water. */
    private static Body dives(final double times) {
        return Body.walker("goes along the bottom", 0.6).pace("walk", 0.1, 1.95).dives(times).done();
    }

    @Test
    void whoGoesAlongTheBottomComesToWhomeverIsInDeepWater() {
        final Lands.Drawn lake = lake((x, z) -> shelving(x, 44));
        final Route in = find(lake, dives(3), new Search.Ask(8.5, GROUND, 24.5, 26.5, GROUND - 3, 24.5));
        assertTrue(in.found() && !in.adrift() && last(in).y1() == GROUND - 3, in.why() + ": " + in.legs());
        // from the bottom on to another place there, and to either shore, however long it is under water for that
        for (final double x : new double[] {36.5, 46.5, 8.5}) {
            final Route on = find(lake, dives(10), new Search.Ask(26.5, GROUND - 3, 24.5, x, x == 36.5 ? GROUND - 3 : GROUND, 24.5));
            assertTrue(on.found() && !on.adrift(), x + ": " + on.why() + ": " + on.legs());
        }
        // on a pillar in the lake nobody comes to them: as near as it can get, which is no shore
        final Route near = find((x, y, z) -> x == 30 && z == 24 && y < GROUND + 5 ? Floors.SOLID : lake.at(x, y, z), dives(3), new Search.Ask(26.5, GROUND - 3, 24.5, 30.5, GROUND + 5, 24.5));
        assertTrue(!near.found() && last(near).x1() > 26 && last(near).y1() == GROUND - 3, near.why() + ": " + near.legs());
        // where it may not wade now, it does not go in at all
        assertFalse(find(lake, dives(3), new Search.Ask(8.5, GROUND, 24.5, 26.5, GROUND - 3, 24.5, 0.75, Set.of("walk"), null, 20000)).found());
    }

    @Test
    void howFarItGoesRoundDeepWaterItsBodySays() {
        final Lands.Drawn lake = lake((x, z) -> z < 8 ? 0 : shelving(x, 30));
        final Search.Ask over = ask(8.5, 24.5, 33.5, 24.5);
        assertTrue(under(find(lake, dives(1), over)) > 10, "straight through is sooner");
        assertEquals(0, under(find(lake, dives(4), over)), "the way round is worth it");
    }

    /** Off a sheer edge into a pool: {@code drawn} says what stands where the land lies open, from x 20 on. */
    private static Route into(final Body body, final int floor, final Lands.Drawn drawn) {
        return find(flat((x, y, z) -> x < 20 || x >= 30 || z < 18 || z >= 30 || y < floor ? 9 : y >= 40 ? Lands.AIR : drawn.at(x, y, z)), body, new Search.Ask(8.5, GROUND, 24.5, 25.5, floor, 24.5));
    }

    /** Whoever falls into water comes to no harm: only what it falls through the air counts, and what lies under that water however deep. */
    @Test
    void whoGoesAlongTheBottomFallsIntoWaterHoweverDeepThatIs() {
        for (int deep = 1; deep <= 17; deep++) {
            final int floor = GROUND - deep;
            final Lands.Drawn full = (x, y, z) -> y < GROUND ? Floors.WATER : Lands.AIR;
            assertTrue(into(dives(3), floor, full).found(), deep + " deep");
            if (deep > 1) assertFalse(into(MAN, floor, full).found(), "one that does not dive, " + deep + " deep");
        }
        // three blocks down to the water it falls, and not four, however deep that is
        for (final int deep : new int[] {1, 2, 9}) {
            for (final int over : new int[] {3, 4}) {
                final Route r = into(dives(3), GROUND - over - deep, (x, y, z) -> y < GROUND - over ? Floors.WATER : Lands.AIR);
                assertEquals(over == 3, r.found(), deep + " deep, " + over + " down to it");
            }
        }
        // a sheet of water in the air holds nobody up: it falls on out of that
        for (final int under : new int[] {3, 4}) {
            assertEquals(under == 3, into(dives(3), GROUND - 2 - under, (x, y, z) -> y < GROUND && y >= GROUND - 2 ? Floors.WATER : Lands.AIR).found(), under + " of air under the water");
        }
        // under water too: from a shelf in the lake down to its bed
        final Route shelf = into(dives(3), GROUND - 14, (x, y, z) -> y >= GROUND ? Lands.AIR : x < 23 && y < GROUND - 3 ? Floors.SOLID : Floors.WATER);
        assertTrue(shelf.found() && shelf.legs().stream().filter(l -> l.way().name.equals("drop")).count() <= 2, shelf.why() + ": " + shelf.legs());
        // what harms lies on the bed
        assertFalse(into(dives(3), GROUND - 9, (x, y, z) -> y >= GROUND ? Lands.AIR : y == GROUND - 9 ? Floors.HARM : Floors.WATER).found());
    }

    /** It rises to a bank no higher than the water, though it does not jump; on dry land it goes up no more than its stride. */
    @Test
    void whoGoesAlongTheBottomRisesOutOfThat() {
        for (final int over : new int[] {0, 1}) {
            for (final int deep : new int[] {2, 5, 14}) {
                final Lands.Drawn pool = flat((x, y, z) -> x < 20 || x >= 30 || z < 18 || z >= 30 || y < GROUND - over - deep ? 9 : y < GROUND - over ? Floors.WATER : Lands.AIR);
                final Route r = find(pool, dives(3), new Search.Ask(25.5, GROUND - over - deep, 24.5, 40.5, GROUND, 24.5));
                assertEquals(over == 0, r.found(), deep + " deep, " + over + " over it: " + r.why());
            }
        }
        final Lands.Drawn step = flat((x, y, z) -> x >= 20 && y >= GROUND && y < GROUND + 2 ? Floors.SOLID : 9);
        assertFalse(find(step, dives(3), new Search.Ask(8.5, GROUND, 24.5, 30.5, GROUND + 2, 24.5)).found());
    }

    // ---- up a full block ----

    /** As the game's common creatures are: a stride of 0.6, and a jump. */
    static final Body COMMON = Body.walker("common", 0.6).pace("walk", 0.11, 1.95).pace("run", 0.2, 1.95).step(0.6).jump(1.25).done();
    private static final Body NO_JUMP = Body.walker("common", 0.6).pace("run", 0.2, 1.95).step(0.6).done();

    /** Land that lies so many blocks higher from x 24 on. */
    private static Lands.Drawn higher(final int high) {
        return flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + high ? Floors.SOLID : 9);
    }

    @Test
    void aCommonCreatureJumpsUpAFullBlockAndNoHigher() {
        final Search.Ask up = new Search.Ask(12.5, GROUND, 24.5, 36.5, GROUND + 1, 24.5);
        final Route r = find(higher(1), COMMON, up);
        assertTrue(r.found(), r.why().toString());
        assertEquals(List.of("walk", "jump"), ways(r));
        assertFalse(find(higher(1), NO_JUMP, up).found(), "a stride of 0.6 leads up no block");
        assertEquals(List.of("walk"), ways(find(higher(1), MAN, up)), "who strides up one needs no jump");
        assertFalse(find(higher(2), COMMON, new Search.Ask(12.5, GROUND, 24.5, 36.5, GROUND + 2, 24.5)).found(), "two are too high");
        // on level ground it is no use to anybody
        assertEquals(find(OPEN, NO_JUMP).legs().toString(), find(OPEN, COMMON).legs().toString());
    }

    @Test
    void howHighTheGameLiftsOneThatJumps() {
        assertEquals(1.2522, Ways.jumps(0.42, 0.08), 1e-4);
        assertEquals(0, Ways.jumps(0, 0.08));
        assertTrue(Ways.jumps(0.42, 0) < 100, "where nothing falls it ends all the same");
    }

    @Test
    void itJumpsOnlyWhereItsHeadHasRoom() {
        final Search.Ask up = new Search.Ask(12.5, GROUND, 24.5, 36.5, GROUND + 1, 24.5);
        for (final int over : new int[] {2, 3}) { // the roof before the ledge, so many blocks over the lower ground; and none over the ledge
            final Lands.Drawn low = flat((x, y, z) -> x >= 24 ? y >= GROUND && y < GROUND + 1 ? Floors.SOLID : 9 : x >= 20 && y == GROUND + over ? Floors.SOLID : 9);
            assertEquals(over == 3, find(low, COMMON, up).found(), "a roof " + over + " over it");
        }
        // and room to stand on it
        final Lands.Drawn shut = flat((x, y, z) -> x >= 24 && (y >= GROUND && y < GROUND + 1 || y == GROUND + 2) ? Floors.SOLID : 9);
        assertFalse(find(shut, COMMON, up).found());
        // a low one that jumps far higher than itself: nothing may hang halfway up either
        final Body frog = Body.walker("frog", 0.5).pace("hop", 0.2, 0.5).step(0.5).jump(2.25).done();
        for (final boolean plate : new boolean[] {false, true}) {
            final Lands.Drawn two = flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 2 || plate && x == 23 && y == GROUND + 1 ? Floors.SOLID : 9);
            assertEquals(!plate, find(two, frog, new Search.Ask(12.5, GROUND, 24.5, 36.5, GROUND + 2, 24.5)).found(), "a plate: " + plate);
        }
    }

    @Test
    void inDeepWaterItRisesToABankAsHighAsThat() {
        for (final int deep : new int[] {2, 3, 5}) {
            final Lands.Drawn pool = lake((x, z) -> x >= 20 && x < 28 && z >= 20 && z < 28 ? deep : 0);
            final Route r = out(pool, COMMON, 24.5, 24.5, 40.5, 24.5);
            assertTrue(r.found() && r.adrift() && ways(r).contains("jump"), deep + " deep: " + r.why());
            assertEquals(Route.Why.ADRIFT, out(pool, NO_JUMP, 24.5, 24.5, 40.5, 24.5).why());
        }
        // a wall about it, a block higher than the water
        final Lands.Drawn walled = flat((x, y, z) -> x >= 20 && x < 28 && z >= 20 && z < 28 ? y >= GROUND ? 9 : y >= GROUND - 3 ? Floors.WATER : Floors.SOLID : y == GROUND ? Floors.SOLID : 9);
        assertFalse(out(walled, COMMON, 24.5, 24.5, 40.5, 24.5).found());
        // dry, the same pit is too deep for it
        final Lands.Drawn pit = flat((x, y, z) -> x >= 20 && x < 28 && z >= 20 && z < 28 && y >= GROUND - 3 ? Lands.AIR : 9);
        assertFalse(out(pit, COMMON, 24.5, 24.5, 40.5, 24.5).found());
    }

    @Test
    void onAShoalThatItCannotLeaveItKeepsOutOfTheDeepWaterInIt() {
        // two bars with a trench between them that is a block deeper; the way round that is long, and no shore is near
        final Lands.Drawn bars = lake((x, z) -> x >= 10 && x < 34 && z >= 18 && z < 27 ? z == 22 && x < 31 ? 2 : 1 : 4);
        final Search s = new Search(map(bars), MAN, new Search.Ask(11.5, GROUND - 1, 19.5, 11.5, GROUND, 40.5));
        while (s.work(5) != Search.Now.DONE) assertEquals(0, under(s.route()), "it sets out through the trench: " + s.route().legs());
        final Route r = s.route();
        assertTrue(r.why() == Route.Why.TOO_FAR && !r.adrift(), "it is told " + r.why());
        assertEquals(0, under(r), r.legs().toString());
        assertTrue(last(r).z1() > 26, "it goes round, as near to its goal as it can: " + r.legs());
    }

    @Test
    void outOfAPoolWithSteepBanksItClimbsAndNeverLeaps() {
        final Lands.Drawn pool = lake((x, z) -> x >= 20 && x < 28 && z >= 20 && z < 28 ? 3 : 0);
        final Route none = out(pool, MAN, 24.5, 24.5, 40.5, 24.5);
        assertTrue(none.why() == Route.Why.ADRIFT && none.legs().isEmpty(), none.toString());
        final Ways.Leap leap = new Ways.Leap(1, 8, 4, 1, 0, 1.95, (far, up) -> 5);
        assertFalse(out(pool, Body.walker("leaps", 0.6).pace("run", 0.2, 1.95).way(leap).done(), 24.5, 24.5, 40.5, 24.5).found());
        final Route up = out(pool, Body.walker("climbs", 0.6).pace("run", 0.2, 1.95).way(leap).way(new Ways.Climb(3, 50)).done(), 24.5, 24.5, 40.5, 24.5);
        assertTrue(up.found() && ways(up).contains("climb") && !ways(up).contains("leap"), ways(up).toString());
    }

    @Test
    void itGoesOverADryBridgeWhereThatIsSooner() {
        final Lands.Drawn bridge = (x, y, z) -> z == 28 && y < GROUND ? Floors.SOLID : river(1).at(x, y, z);
        final Route r = find(bridge, MAN);
        assertTrue(r.legs().stream().anyMatch(l -> l.z1() > 28), r.legs().toString());
        // it may cut the corner through the water where that costs nothing, but the river is six wide
        assertTrue(r.legs().stream().filter(l -> l.way().name.equals("wade")).mapToDouble(Leg::far).sum() < 3, r.legs().toString());
        assertTrue(r.ticks() < find(river(1), MAN).ticks() - 5);
    }

    @Test
    void itNeverTreadsOnWhatHarms() {
        final Lands.Drawn strip = flat((x, y, z) -> x == 24 && y == GROUND - 1 && z < 40 ? Floors.HARM : 9);
        final Route r = find(strip, MAN);
        assertTrue(r.found());
        assertTrue(r.legs().stream().anyMatch(l -> l.z1() >= 40.3), "round it: " + r.legs());
        assertFalse(find(flat((x, y, z) -> x == 24 && y == GROUND - 1 ? Floors.HARM : 9), MAN).found());
    }

    @Test
    void whoeverStandsInWhatHarmsGetsOutOfIt() {
        final Lands.Drawn block = flat((x, y, z) -> x == 24 && z == 24 && y == GROUND - 1 ? Floors.HARM : 9);
        assertTrue(find(block, MAN, ask(24.5, 24.5, 40.5, 24.5)).found(), "on what harms");
        assertTrue(find(block, LESHY, ask(24, 24, 40, 24)).found(), "with one foot on it");
        assertTrue(find(flat((x, y, z) -> x == 24 && z == 24 && y == GROUND ? Floors.HARM : 9), MAN, ask(24.5, 24.5, 40.5, 24.5)).found(), "in a fire");
        // a field of it: out by the nearest edge, and then round it
        final Lands.Drawn field = flat((x, y, z) -> x >= 10 && x < 38 && z >= 10 && z < 38 && y == GROUND - 1 ? Floors.HARM : 9);
        final Route r = find(field, MAN, ask(11.5, 24.5, 42.5, 24.5));
        assertTrue(r.found());
        assertTrue(r.legs().stream().anyMatch(l -> l.x1() < 10), r.legs().toString());
    }

    @Test
    void aStraightWayIsLookedAtBeforeAnyPlace() {
        final Search s = new Search(map(OPEN), MAN, ask(8.5, 24.5, 40.5, 24.5));
        s.work(Integer.MAX_VALUE);
        assertTrue(s.route().found());
        assertEquals(1, s.looked());
    }

    @Test
    void aStraightWayThroughMuchWaterIsNoAnswer() {
        final Route r = find(flat((x, y, z) -> x >= 16 && x < 30 && z >= 20 && z < 29 && y == GROUND - 1 ? Floors.WATER : 9), MAN);
        assertTrue(r.found());
        assertTrue(r.legs().stream().filter(l -> l.way().name.equals("wade")).mapToDouble(Leg::far).sum() < 5, "it cuts a corner at the most: " + r.legs());
    }

    /** The same land looked over with all precision and with less: ways found, places looked at, ticks of the ways. */
    private static double[] looks(final IntFunction<Lands.Drawn> lands, final Body body, final double precision) {
        final double[] sum = new double[3];
        for (int seed = 1; seed <= 8; seed++) {
            final Lands.Drawn land = lands.apply(seed);
            final Floors map = Lands.floors(land, Lands.WIDE, 112, Lands.WIDE);
            final Search.Ask a = WayTrial.between(land, map, body, seed);
            final Search s = new Search(map, body, new Search.Ask(a.x0(), a.y0(), a.z0(), a.x1(), a.y1(), a.z1(), a.near(), null, null, 20000, precision));
            s.work(Integer.MAX_VALUE);
            if (s.route().found()) sum[0]++;
            sum[1] += s.looked();
            sum[2] += s.route().ticks();
        }
        return sum;
    }

    @Test
    void withLessPrecisionItLooksAtFewerPlacesAndFindsAsManyWays() {
        final double[] all = looks(Lands::fences, MAN, 1);
        final double[] less = looks(Lands::fences, MAN, 0.75);
        assertEquals(all[0], less[0]);
        assertTrue(less[1] < all[1] / 2, less[1] + " places, where the best way takes " + all[1]);
        assertTrue(less[2] < all[2] * 1.1, less[2] + " ticks, where the best way takes " + all[2]);
        // where hardly any way leads there, it has to look at all there is: that is dear enough once
        final IntFunction<Lands.Drawn> terraces = seed -> Lands.drawn(Lands.trial().get("terraces 3 high").apply(seed));
        final double[] none = looks(terraces, MAN, 1);
        final double[] rough = looks(terraces, MAN, 0.75);
        assertEquals(none[0], rough[0]);
        assertTrue(rough[1] <= none[1], rough[1] + " places, where the best way takes " + none[1]);
    }

    @Test
    void oneStepIntoTheWaterDoesNotSlowTheWholeWay() {
        final Lands.Drawn shore = flat((x, y, z) -> x >= 40 && x < 46 && y == GROUND - 1 ? Floors.WATER : 9);
        final Route r = find(shore, MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5, 0, null, null, 20000));
        assertTrue(r.found());
        assertEquals(List.of("walk", "wade"), ways(r));
        assertEquals(31.75 / 0.2, r.legs().get(0).ticks(), 1, r.legs().toString());
    }

    // ---- climbing, letting itself down, leaping ----

    @Test
    void itClimbsThreeAndNotFour() {
        assertTrue(ways(find(wall(3, NO_GAP), LESHY)).containsAll(List.of("climb", "down")));
        assertFalse(find(wall(4, NO_GAP), LESHY, new Search.Ask(8, GROUND, 24, 40, GROUND, 24, 0.75, Set.of("walk", "climb", "down"), null, 20000)).found());
        assertFalse(find(wall(3, NO_GAP), LESHY, new Search.Ask(8, GROUND, 24, 40, GROUND, 24, 0.75, Set.of("walk", "climb"), null, 20000)).found(), "a way that is not allowed now is not taken");
    }

    @Test
    void itDoesNotClimbWithoutRoomOverIt() {
        final Lands.Drawn step = flat((x, y, z) -> x >= 24 && y < GROUND + 3 ? Floors.SOLID : 9);
        final Search.Ask up = new Search.Ask(8, GROUND, 24, 40, GROUND + 3, 24);
        assertTrue(find(step, LESHY, up).found());
        final Lands.Drawn roofed = (x, y, z) -> y == GROUND + 5 && x < 24 ? Floors.SOLID : step.at(x, y, z);
        assertFalse(find(roofed, LESHY, up).found(), "a roof over where it pulls itself up");
    }

    private static Lands.Drawn gorge(final int wide) {
        return flat((x, y, z) -> x >= 20 && x < 20 + wide && y >= 3 ? Lands.AIR : 9);
    }

    @Test
    void itLeapsWhereNothingElseLeads() {
        final Route r = find(gorge(7), LESHY);
        assertTrue(r.found());
        assertEquals(1, r.legs().stream().filter(l -> l.way().name.equals("leap")).count(), r.legs().toString());
        assertTrue(find(gorge(12), LESHY).found(), "as far as it can");
        assertFalse(find(gorge(13), LESHY).found(), "too far for it");
        assertFalse(find(gorge(7), MAN).found(), "nor has everyone legs for it");
        final Lands.Drawn low = (x, y, z) -> y >= GROUND + 5 && y < GROUND + 8 && x >= 19 && x < 28 ? Floors.SOLID : gorge(7).at(x, y, z);
        assertFalse(find(low, LESHY).found(), "a roof in the way of its arc");
    }

    @Test
    void itLeapsOnlyWhereItCanRunUp() {
        // a ledge two wide along a gorge, and the other side only far from where it begins: there it must leap straight over
        final Lands.Drawn open = (x, y, z) -> y < 3 || y < GROUND && (x < 20 || x >= 28 && z >= 24) ? Floors.SOLID : Lands.AIR;
        final Lands.Drawn walled = (x, y, z) -> x < 18 && y >= GROUND && y < GROUND + 9 ? Floors.SOLID : open.at(x, y, z);
        final Search.Ask over = ask(19, 6, 40, 34);
        assertTrue(ways(find(open, LESHY, over)).contains("leap"));
        assertFalse(find(walled, LESHY, over).found(), "a wall behind it: no six blocks to run up");
    }

    /** One that climbs, and one whose climb wants a ledge three blocks wide and deep that lies level, a whole number of blocks high. */
    private static final Body CLIMBS = Body.walker("climbs", 1.9).pace("walk", 0.05, 4.95).drop(1).way(new Ways.Climb(3, 50)).done();
    private static final Body PULLS = Body.walker("pulls itself up", 1.9).pace("walk", 0.05, 4.95).drop(1).way(new Ways.Climb(3, 50, 4.95, 3, 0.1)).done();
    private static final Search.Ask UP = new Search.Ask(8, GROUND, 24, 40, GROUND + 3, 24);

    /** Ground three higher from x 24 on, and what is laid on it or before it. */
    private static Lands.Drawn terrace(final Lands.Drawn more) {
        return flat((x, y, z) -> {
            final int m = more.at(x, y, z);
            return m != 9 ? m : x >= 24 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9;
        });
    }

    private static void onlyClimbs(final Lands.Drawn land, final Search.Ask ask, final String why) {
        assertTrue(ways(find(land, CLIMBS, ask)).contains("climb"), why);
        assertFalse(find(land, PULLS, ask).found(), why);
    }

    @Test
    void aClimbThatWantsALevelLedgeIsNotTriedElsewhere() {
        assertTrue(ways(find(terrace((x, y, z) -> 9), PULLS, UP)).contains("climb"));
        onlyClimbs(terrace((x, y, z) -> x == 26 && y == GROUND + 3 ? Floors.SOLID : 9), UP, "a step right behind the edge");
        onlyClimbs(terrace((x, y, z) -> x == 24 && z % 3 == 0 && y == GROUND + 2 ? Lands.AIR : 9), UP, "an edge with teeth");
        onlyClimbs(terrace((x, y, z) -> x == 21 && y >= GROUND && y < GROUND + 6 && z % 3 == 0 ? Floors.SOLID : 9), UP, "posts right behind where it would begin");
        onlyClimbs(terrace((x, y, z) -> x < 23 && y == GROUND - 1 ? Lands.AIR : 9), new Search.Ask(8, GROUND - 1, 24, 40, GROUND + 3, 24), "it would begin half on a step");
    }

    @Test
    void aClimbThatWantsWholeBlocksLeavesAHalf() {
        final Floors f = map(OPEN);
        for (int cx = 0; cx < 3; cx++) for (int cz = 0; cz < 3; cz++) {
            final Floors.Maker m = new Floors.Maker();
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) m.add(x, z, 0, 4 * 16 + (cx * 16 + x >= 24 ? 40 : 0), Floors.SOLID);
            f.set(cx, 1, cz, m.done());
        }
        for (final Body body : List.of(CLIMBS, PULLS)) {
            final Search s = new Search(f, body, new Search.Ask(8, GROUND, 24, 40, GROUND + 2.5, 24));
            s.work(Integer.MAX_VALUE);
            assertEquals(body == CLIMBS, s.route().found(), "two blocks and a half: " + body.name);
        }
    }

    @Test
    void aLeapThatWantsLevelGroundIsNotTriedElsewhere() {
        final Body leaps = Body.walker("leaps", 1.9).pace("run", 0.35, 3.4).drop(1).way(new Ways.Leap(6, 14, 4, 8, 1.2, 1.2, 3.4, (far, up) -> 40)).done();
        final Body lands = Body.walker("lands", 1.9).pace("run", 0.35, 3.4).drop(1).way(new Ways.Leap(6, 14, 4, 8, 1.2, 1.2, 3.4, 2.8, 2.9, (far, up) -> 40)).done();
        final Search.Ask over = ask(8, 24, 40, 24);
        assertTrue(ways(find(gorge(6), lands, over)).contains("leap"));
        final Map<String, Lands.Drawn> rough = Map.of(
                "stones wherever it could come down", (x, y, z) -> x >= 26 && x % 3 == 0 && z % 3 == 0 && y == GROUND ? Floors.SOLID : gorge(6).at(x, y, z),
                "room to come down, and a step down right behind it", (x, y, z) -> x >= 31 && x < 40 && y == GROUND - 1 ? Lands.AIR : gorge(6).at(x, y, z),
                "a step on its run-up", (x, y, z) -> x == 17 && y == GROUND ? Floors.SOLID : gorge(6).at(x, y, z),
                "it would begin on a slope", (x, y, z) -> x < 19 && y == GROUND - 1 ? Lands.AIR : gorge(6).at(x, y, z),
                "a lane as wide as itself up to the edge", (x, y, z) -> x >= 14 && x < 20 && z != 24 && z != 23 && y >= GROUND && y < GROUND + 9 ? Floors.SOLID : gorge(6).at(x, y, z));
        rough.forEach((why, land) -> {
            assertTrue(ways(find(land, leaps, over)).contains("leap"), why);
            assertFalse(find(land, lands, over).found(), why);
        });
    }

    /** As the pack's Leshy leaps, and climbs three blocks. */
    private static Body.Maker leapsUp(final double most) {
        return Body.walker("leaps up", 1.9).pace("run", 0.35, 3.4).drop(2).way(new Ways.Leap(8, 16, most, 8, 1.3, 1.3, 4.95, 2.8, 2.9, (far, up) -> 60 + 1.5 * far));
    }

    @Test
    void upALedgeItLeapsFromSomeBlocksBefore() {
        final Ways.Climb climb = new Ways.Climb(3, 70, 4.95, 3, 0.1);
        for (final int high : new int[] {2, 3, 4, 5, 6}) {
            final Lands.Drawn ledge = flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + high ? Floors.SOLID : 9);
            for (final double z : new double[] {24, 34}) { // straight at it, and aslant
                final Search.Ask up = new Search.Ask(8, GROUND, 24, 40, GROUND + high, z);
                final Route r = find(ledge, leapsUp(5).done(), up);
                assertEquals(high <= 5, r.found(), high + " high: " + r.why());
                if (high > 5) continue;
                final Leg leap = r.legs().stream().filter(l -> l.way().name.equals("leap")).findFirst().orElseThrow();
                assertTrue(leap.x0() < 21.5 && leap.y0() == GROUND && leap.x1() > 25, "it needs room for its arc: " + r.legs());
                assertEquals(high > 3 ? "leap" : "climb", ways(find(ledge, leapsUp(5).way(climb).done(), up)).get(1), "what it climbs it does not leap up, " + high + " high");
            }
        }
        // ground like a chessboard leaves it no place to begin, and a roof no room to fly
        final Search.Ask up = new Search.Ask(8, GROUND, 24, 40, GROUND + 4, 24);
        final Lands.Drawn four = flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        assertFalse(find((x, y, z) -> x >= 10 && x < 24 && y == GROUND - 1 && (x + z) % 2 == 0 ? Lands.AIR : four.at(x, y, z), leapsUp(5).done(), up).found(), "no level ground before it");
        assertFalse(find((x, y, z) -> y >= GROUND + 9 ? Floors.SOLID : four.at(x, y, z), leapsUp(5).done(), up).found(), "too low over it");
    }

    @Test
    void itClimbsThroughNothingAndLetsItselfDownThroughNothing() {
        final Body cat = Body.walker("cat", 0.6).pace("walk", 0.2, 0.9).drop(0).way(new Ways.Climb(3, 20)).way(new Ways.Down(3, 15)).done();
        // a cellar two high, its ceiling as high as the ledge at its end
        final Lands.Drawn ledge = flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        final Search.Ask up = new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND + 3, 24.5);
        assertTrue(find(ledge, cat, up).found());
        assertFalse(find((x, y, z) -> x < 24 && y == GROUND + 2 ? Floors.SOLID : ledge.at(x, y, z), cat, up).found(), "a ceiling over its head");
        // a floor three deeper that begins under a wall
        final Lands.Drawn deeper = flat((x, y, z) -> x >= 24 && y >= GROUND - 3 ? Lands.AIR : 9);
        final Search.Ask down = new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND - 3, 24.5);
        assertTrue(find(deeper, cat, down).found());
        assertFalse(find((x, y, z) -> x >= 24 && y >= GROUND ? Floors.SOLID : deeper.at(x, y, z), cat, down).found(), "a wall right before it");
    }

    @Test
    void itWalksRoundUnlessThatIsMuchFarther() {
        final Lands.Drawn near = (x, y, z) -> z >= 30 && y < GROUND ? Floors.SOLID : gorge(7).at(x, y, z);
        assertEquals(List.of("walk"), ways(find(near, LESHY)), "a bridge a few steps aside");
        final Lands.Drawn far = flat((x, y, z) -> x >= 20 && x < 27 && z >= 4 && y >= 3 ? Lands.AIR : 9);
        final Route r = find(far, LESHY, ask(17, 44, 30, 44));
        assertTrue(ways(r).contains("leap"), "round it is three times as long: " + r.legs());
    }

    @Test
    void aLeapThatSavesLittleIsNotLookedFor() {
        // the bridge makes the way a third longer: a leap would be sooner, and is found by whoever looks for them everywhere
        final Lands.Drawn bridge = (x, y, z) -> z >= 36 && y < GROUND ? Floors.SOLID : gorge(7).at(x, y, z);
        final Way leap = new Ways.Leap(4, 12, 4, 8, 6, 3.4, (far, up) -> 40);
        final Route walks = find(bridge, Body.walker("leaper", 1.9).pace("run", 0.35, 3.4).way(leap).done());
        final Route leaps = find(bridge, Body.walker("leaps wherever it can", 1.9).pace("run", 0.35, 3.4).way(leap).always().done());
        assertEquals(List.of("walk"), ways(walks));
        assertTrue(ways(leaps).contains("leap"), leaps.legs().toString());
        assertTrue(leaps.ticks() < walks.ticks(), leaps.ticks() + " and " + walks.ticks());
    }

    @Test
    void aDearWayIsToldTheSameWheneverItIsAskedFor() {
        // it is asked at places that were looked at long before: what cuts them short must be what it was then
        final Lands.Drawn wall = wall(5, NO_GAP);
        final Map<List<Integer>, Integer> late = new HashMap<>();
        final Map<List<Integer>, Integer> soon = new HashMap<>();
        assertFalse(find(wall, probe(late).done()).found());
        assertFalse(find(wall, probe(soon).always().done()).found());
        assertTrue(late.size() > 50, "asked at " + late.size() + " places");
        late.forEach((place, cuts) -> assertEquals(soon.get(place), cuts, "at " + place));
    }

    /** A body with a dear way that leads nowhere, and notes on how many sides walking is cut short where it is asked. */
    private static Body.Maker probe(final Map<List<Integer>, Integer> cuts) {
        return Body.walker("probes", 1.9).pace("run", 0.35, 3.4).drop(1).way(new Way("probe", false, true) {
            @Override
            protected void look(final Here here) {
                int n = 0;
                for (int d = 0; d < 8; d++) if (here.cut(d)) n++;
                cuts.put(List.of(here.x, here.y, here.z), n);
            }
        });
    }

    @Test
    void aNewKindOfWayIsOneMoreEntry() {
        final Way burrows = new Way("burrow", false, false) {
            @Override
            protected void look(final Here here) {
                for (int far = 4; far <= 8; far++) {
                    final int ground = here.ground(here.x + far, here.z, here.y, 0);
                    if (ground == here.y) here.offer(here.x + far, ground, here.z, 100);
                }
            }
        };
        final Body mole = Body.walker("mole", 0.8).pace("walk", 0.1, 0.8).way(burrows).done();
        final Route r = find(wall(5, NO_GAP), mole);
        assertTrue(r.found());
        assertEquals(1, r.legs().stream().filter(l -> l.way() == burrows).count());
        assertEquals(100, r.legs().stream().filter(l -> l.way() == burrows).findFirst().orElseThrow().ticks(), 1e-3);
    }

    @Test
    void whoeverTurnsSlowlyTakesTheWayWithFewerCorners() {
        // two rooms, and between them a passage with four corners and a straight one that is ten blocks farther
        final Lands.Drawn rooms = flat((x, y, z) -> {
            if (y < GROUND || y >= GROUND + 5) return 9;
            final boolean room = z >= 10 && z < 30 && (x >= 4 && x < 10 || x >= 36 && x < 42);
            final boolean corners = z == 12 && x >= 10 && x < 36 && (x <= 22 || x >= 26) || z == 16 && x >= 22 && x <= 26 || (x == 22 || x == 26) && z >= 12 && z <= 16;
            return room || corners || z == 24 && x >= 10 && x < 36 ? 9 : Floors.SOLID;
        });
        final Search.Ask between = ask(6.5, 12.5, 40.5, 12.5);
        final Route quick = find(rooms, Body.walker("quick", 0.6).pace("walk", 0.2, 1.8).turn(2).turns(0).done(), between);
        final Route slow = find(rooms, Body.walker("slow", 0.6).pace("walk", 0.2, 1.8).turn(2).turns(1).done(), between);
        assertTrue(quick.legs().stream().allMatch(l -> l.z1() < 18), quick.legs().toString());
        assertTrue(slow.legs().stream().anyMatch(l -> l.z1() > 23), slow.legs().toString());
    }

    @Test
    void aRouteTakesWhatItsMovesTake() {
        final Route r = find(wall(3, NO_GAP), LESHY); // up one side, fifty ticks, and down the other, thirty-five
        final double moves = r.legs().stream().filter(l -> !l.way().foot).mapToDouble(Leg::ticks).sum();
        assertEquals(85, moves, 0.01, r.legs().toString());
        final double foot = r.legs().stream().filter(l -> l.way().foot).mapToDouble(l -> l.far() / l.pace()).sum();
        assertEquals(foot + moves, r.ticks(), 0.1);
        final Route fell = find(flat((x, y, z) -> x >= 24 && y >= GROUND - 3 ? Lands.AIR : 9), MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND - 3, 24.5));
        assertEquals(1 / 0.2 + Ways.falls(3), fell.legs().stream().filter(l -> l.way().name.equals("drop")).findFirst().orElseThrow().ticks(), 0.01);
    }

    // ---- footing and steep ground ----

    @Test
    void itsLimbsMustFindFootholds() {
        // a ledge two wide along a drop: its box has room there, two of its feet have none
        final Lands.Drawn ledge = ledge(3);
        final Search.Ask along = new Search.Ask(8, GROUND, 24, 40, GROUND, 24, 0.75, Set.of("walk"), null, 20000);
        final Body wide = Body.walker("wide", 1.9).pace("walk", 0.1, 3).limb(1.2, 1.5, 0.5, 1, 1).limb(1.2, -1.5, 0.5, 1, 1).done();
        final Body same = Body.walker("same", 1.9).pace("walk", 0.1, 3).done();
        assertTrue(find(ledge, same, along).found());
        // however deep the drop is: ground below its reach is none, whether it lies in the same cube of the map or not
        for (int deep = 3; deep < GROUND - 1; deep++) assertFalse(find(ledge(deep), wide, along).found(), "the drop ends at " + deep);
        assertTrue(find(ledge(GROUND - 1), wide, along).found(), "one block down it does reach");
        assertTrue(find(OPEN, wide, along).found());
        assertTrue(find(ledge, Body.walker("reaching", 1.9).pace("walk", 0.1, 3).limb(1.2, 1.5, 0.7, 1, 1).limb(1.2, -1.5, 0.7, 1, 1).done(), along).found(), "one that reaches to the ledge");
    }

    /** A ledge two wide, sixteen long, with a drop on both sides of it down to that height. */
    private static Lands.Drawn ledge(final int deep) {
        return flat((x, y, z) -> x >= 16 && x < 32 && (z < 23 || z >= 25) && y >= deep ? Lands.AIR : 9);
    }

    @Test
    void aPlaceWithoutFootholdsOneWayMayHaveThemAnother() {
        // onto a path one wide over nothing: come to slantwise its foot ahead hangs in the air, straight on it does not
        final Lands.Drawn path = flat((x, y, z) -> x >= 24 && z != 24 && y >= 3 ? Lands.AIR : 9);
        final Body b = Body.walker("one foot ahead", 0.6).pace("walk", 0.1, 1).limb(1.2, 0, 0.3, 1, 1).turns(0).done();
        assertTrue(find(path, b, ask(10.5, 24.5, 40.5, 24.5)).found());
        assertTrue(find(path, b, ask(10.5, 10.5, 40.5, 24.5)).found(), "from beside it");
    }

    @Test
    void itGoesUpASteepSlopeAtItsOwnPace() {
        final Lands.Drawn slope = (x, y, z) -> y < Math.min(40, Math.max(GROUND, x)) ? Floors.SOLID : Lands.AIR;
        final Search.Ask up = new Search.Ask(8, GROUND, 24, 46, 40, 24);
        final Body slow = Body.walker("slow", 0.8).pace("walk", 0.1, 1).pace("run", 0.3, 1).steep(new Line.Steep(6, 8, 2, 12), 0.1).done();
        final Route r = find(slope, slow, up);
        assertTrue(r.legs().stream().anyMatch(l -> l.pace() == 0.1 && l.y1() - l.y0() > 12), r.legs().toString());
        assertTrue(r.legs().stream().anyMatch(l -> l.pace() == 0.3), "and runs on the flat");
        assertEquals(1, find(slope, Body.walker("same", 0.8).pace("walk", 0.1, 1).pace("run", 0.3, 1).done(), up).legs().size());
    }

    @Test
    void aSlopeTakenSlantwiseIsNoStaircase() {
        final Lands.Drawn slope = (x, y, z) -> y < GROUND + Math.max(0, Math.min(20, x - 12)) ? Floors.SOLID : Lands.AIR;
        final Route r = find(slope, LESHY, new Search.Ask(6, GROUND, 6, 42, GROUND + 20, 24));
        assertTrue(r.found());
        assertTrue(r.legs().size() <= 4, r.legs().toString());
    }

    @Test
    void underALowRoofItsWayIsPulledStraightToo() {
        final Body crawls = Body.walker("crawls", 0.6).pace("crawl", 0.03, 0.9).pace("walk", 0.1, 1.8).done();
        final Lands.Drawn shut = flat((x, y, z) -> x >= 10 && x < 40 && y >= GROUND + 1 && y < GROUND + 9 ? Floors.SOLID : 9);
        final Route r = find(shut, crawls, ask(8.5, 20.5, 42.5, 27.5));
        assertTrue(r.found());
        assertTrue(r.legs().size() <= 4, r.legs().toString());
    }

    @Test
    void noLineIsSoLongThatLookingAtItTakesATick() {
        final Search s = new Search(Lands.floors(OPEN, 112, 48, 112), MAN, new Search.Ask(8.5, GROUND, 24.5, 104.5, GROUND, 24.5));
        s.work(Integer.MAX_VALUE);
        assertTrue(s.route().found());
        for (final Leg l : s.route().legs()) assertTrue(l.far() <= 64, "a line of " + l.far() + " blocks");
        assertEquals(2, s.route().legs().size(), "and no more of them than it takes");
    }

    @Test
    void aWholeNumberOfBlocksWideItStandsWhereItsBoxDoes() {
        for (int wide = 1; wide <= 4; wide++) {
            // right past an edge one deep: no hair of its box lies on the block above
            final double x = 24 + wide / 2.0;
            final double z = wide % 2 == 0 ? 24 : 24.5;
            final Body b = Body.walker("whole", wide).pace("walk", 0.1, 1).done();
            for (int far = 1; far <= 6; far++) {
                final Route r = find(flat((px, y, pz) -> px >= 24 && y == GROUND - 1 ? Lands.AIR : 9), b, new Search.Ask(x - far, GROUND, z, x, GROUND - 1, z, 0, null, null, 20000));
                assertTrue(r.found());
                assertEquals(GROUND - 1, r.legs().get(r.legs().size() - 1).y1(), wide + " wide, from " + far + " blocks off");
            }
        }
    }

    @Test
    void aFloorMayStandOutOfTheCubeBelow() {
        // half a block out of it, as a slab or a fence on its topmost block does: from a stride above it that is still the ground
        final Floors f = new Floors(0, 0, 0, 1, 3, 1);
        final Floors.Maker low = new Floors.Maker();
        final Floors.Maker high = new Floors.Maker();
        for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            low.add(x, z, 0, x < 8 ? 256 : 264, Floors.SOLID);
            if (x < 8) high.add(x, z, 0, 24, Floors.SOLID);
        }
        f.set(0, 0, 0, low.done());
        f.set(0, 1, 0, high.done());
        f.set(0, 2, 0, Floors.Cube.AIR);
        final Search s = new Search(f, Body.walker("strides", 0.6).pace("walk", 0.1, 1.8).drop(0).done(), new Search.Ask(5.5, 17.5, 8.5, 10.5, 16.5, 8.5));
        s.work(Integer.MAX_VALUE);
        assertTrue(s.route().found());
    }

    // ---- floors over floors ----

    /** Two floors, the upper from y 30 on, and a ramp that leads from one to the other along the far side. */
    static final Lands.Drawn STOREYS = (x, y, z) -> {
        if (y < GROUND) return Floors.SOLID;
        if (z >= 40 && z < 44 && x >= 10 && x < 24) return y < Math.min(30, GROUND + x - 10) ? Floors.SOLID : Lands.AIR;
        return y == 28 || y == 29 ? Floors.SOLID : Lands.AIR;
    };

    @Test
    void itFindsTheFloorAboveAndNotOnlyThePlaceOverIt() {
        final Route up = find(STOREYS, MAN, new Search.Ask(30.5, GROUND, 10.5, 30.5, 30, 10.5));
        assertTrue(up.found());
        assertEquals(30, up.legs().get(up.legs().size() - 1).y1());
        assertTrue(up.ticks() > 60 / 0.2, "by the ramp, far round: " + up.ticks());
        final Route down = find(STOREYS, MAN, new Search.Ask(30.5, 30, 10.5, 30.5, GROUND, 10.5));
        assertTrue(down.found());
        assertEquals(GROUND, down.legs().get(down.legs().size() - 1).y1());
    }

    // ---- why there is no way ----

    @Test
    void itSaysWhyThereIsNoWay() {
        // a room with walls all round it, well within the map
        final Lands.Drawn room = flat((x, y, z) -> y >= GROUND && y < GROUND + 9 && Math.max(Math.abs(x - 12), Math.abs(z - 24)) == 6 ? Floors.SOLID : 9);
        final Route in = find(room, MAN, ask(12.5, 24.5, 40.5, 24.5));
        assertEquals(Route.Why.WALLED_IN, in.why());
        assertFalse(in.legs().isEmpty(), "it leads as near as can be got to");
        assertEquals(17.5, in.legs().get(in.legs().size() - 1).x1(), 0.51);

        final Lands.Drawn pillar = flat((x, y, z) -> x == 40 && z == 24 && y < GROUND + 6 ? Floors.SOLID : 9);
        final Search.Ask atop = new Search.Ask(12.5, GROUND, 24.5, 40.5, GROUND + 6, 24.5);
        assertEquals(Route.Why.TOO_HIGH, find(pillar, MAN, atop).why());

        final Search.Ask behind = new Search.Ask(8.5, GROUND, 24.5, 26.5, GROUND, 24.5, 3, null, null, 20000);
        assertEquals(Route.Why.TOO_FAR, find(wall(9, NO_GAP), MAN, behind).why(), "behind a wall is not too high");

        assertEquals(Route.Why.TOO_FAR, find(wall(9, NO_GAP), MAN, new Search.Ask(12.5, GROUND, 24.5, 40.5, GROUND, 24.5, 0.75, null, null, 10)).why(), "after ten places");
        assertEquals(Route.Why.TOO_FAR, find(OPEN, MAN, ask(12.5, 24.5, 90.5, 24.5)).why(), "beyond its map");
        assertEquals(Route.Why.ADRIFT, find(OPEN, MAN, new Search.Ask(12.5, GROUND + 9, 24.5, 40.5, GROUND, 24.5)).why(), "in the air");
        assertEquals(Route.Why.ADRIFT, find(room, MAN, ask(18.5, 24.5, 40.5, 24.5)).why(), "in a wall");

        final Floors gone = map(OPEN);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) gone.set(1, y, z, Floors.Cube.GONE);
        final Search s = new Search(gone, MAN, ask(8.5, 24.5, 40.5, 24.5));
        s.work(Integer.MAX_VALUE);
        assertEquals(Route.Why.NOT_LOADED, s.route().why());
    }

    @Test
    void whatIsAskedMayLieBetweenTwoPlaces() {
        // a body two wide stands on corners, and the middle of a block is farther from any than was asked
        for (final Lands.Drawn land : List.of(OPEN, wall(5, (x, z) -> z > 40 ? 1 : 0))) assertTrue(find(land, LESHY, new Search.Ask(8, GROUND, 24, 40.5, GROUND, 24.5, 0.5, null, null, 20000)).found(), "straight there, and round a wall");
        assertEquals(Route.Why.ADRIFT, find(OPEN, MAN, new Search.Ask(Double.NaN, GROUND, 24.5, 40.5, GROUND, 24.5)).why(), "nowhere at all");
    }

    // ---- a little at a time ----

    @Test
    void aLittleAtATimeItFindsTheSame() {
        final Lands.Heights h = Lands.trial().get("terraces 3 high").apply(5);
        final Floors f = Lands.floors(h, 112);
        final Search.Ask ask = new Search.Ask(10, 72, 57, 82, 72, 67);
        final Body body = Bodies.leshy();
        final Search whole = new Search(f, body, ask);
        assertEquals(Search.Now.DONE, whole.work(Integer.MAX_VALUE));
        assertTrue(whole.route().found());
        final Search bits = new Search(f, body, ask);
        int calls = 0;
        while (bits.work(50) == Search.Now.LOOKS) {
            calls++;
            if (calls == 20) {
                final Route sofar = bits.route();
                assertEquals(Route.Why.LOOKING, sofar.why());
                assertFalse(sofar.legs().isEmpty(), "the best so far is at hand");
            }
        }
        assertTrue(calls > 20, "it took " + calls + " calls");
        assertEquals(whole.route(), bits.route());
        assertEquals(whole.looked(), bits.looked());
    }

    @Test
    void oneCallDoesNoMoreThanItIsAllowed() {
        // a place is 32 columns read; only the last thing done in a call may go over, and with one place a call each thing is the last
        final long largest = mostRead(5, 1);
        final long most = mostRead(5, 50);
        assertTrue(most <= 50 * 32 + largest, most + " columns in one call, " + largest + " for the largest thing done");
        assertTrue(largest < 112 * 32, "one line across the whole land: " + largest);
        for (int seed = 1; seed <= 12; seed++) mostRead(seed, 200);
    }

    /** The most columns read in any call, the last one too, in which the route is pulled straight. */
    private static long mostRead(final int seed, final int places) {
        final Search s = new Search(Lands.floors(Lands.trial().get("terraces 3 high").apply(seed), 112), Bodies.leshy(), new Search.Ask(10, 72, 57, 82, 72, 67));
        long most = 0;
        long before = 0;
        Search.Now now = Search.Now.LOOKS;
        while (now == Search.Now.LOOKS) {
            now = s.work(places);
            most = Math.max(most, s.read() - before);
            before = s.read();
            assertTrue(now == Search.Now.DONE || s.route().legs().size() <= 12);
            assertTrue(s.read() - before < 112 * 32, "the route so far read " + (s.read() - before) + " columns");
            before = s.read();
        }
        assertEquals(Search.Now.DONE, now);
        return most;
    }

    @Test
    void itReadsOnlyWhatItIsGivenAndAsksForTheRest() {
        final Lands.Drawn land = wall(5, (x, z) -> z > 40 ? 1 : 0);
        final Route known = find(land, LESHY);
        final Floors f = new Floors(0, 0, 0, 3, 3, 3);
        final Search s = new Search(f, LESHY, ask(8, 24, 40, 24));
        final Set<List<Integer>> asked = new HashSet<>();
        Search.Now now = s.work(100);
        for (int i = 0; i < 1000 && now != Search.Now.DONE; i++) {
            if (now == Search.Now.WANTS) {
                final int[] c = s.wants();
                assertTrue(asked.add(List.of(c[0], c[1], c[2])), "asked twice for one cube");
                f.set(c[0], c[1], c[2], Lands.cube(land, c[0], c[1], c[2]));
            }
            now = s.work(100);
        }
        assertEquals(Search.Now.DONE, now);
        assertEquals(known, s.route());
        assertTrue(asked.size() < 27, "all of it, " + asked.size() + " cubes");
    }

    @Test
    void landThatChangesWhileItIsLookedForEndsTheRouteThere() {
        final Floors f = map(flat((x, y, z) -> x == 36 && z == 24 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9)); // else a straight line is all it takes
        final Search s = new Search(f, MAN, ask(8.5, 24.5, 40.5, 24.5));
        int guard = 0;
        while (s.looked() < 25 && guard++ < 1000) s.work(1);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) f.set(1, y, z, Lands.cube(wall(9, NO_GAP), 1, y, z));
        s.work(Integer.MAX_VALUE);
        final Route r = s.route();
        assertFalse(r.found());
        assertTrue(r.legs().isEmpty() || r.legs().get(r.legs().size() - 1).x1() < 23, r.legs().toString());
    }

    // ---- in an area ----

    private static Area area(final double x, final double y, final double z, final double radius) {
        return new Area(x, y, z, radius, 99, Double.NaN);
    }

    /** How far from the area's home its way leads, with every step of it. */
    private static double farthest(final Route r, final Area area) {
        double most = 0;
        for (final Leg l : r.legs()) for (int i = 0; i <= 100; i++) most = Math.max(most, off(area, l, i / 100.0));
        return most;
    }

    /**
     * How far beyond the edge a way leads that has been inside: 0 for one that never leaves. What lifts it over the edge on its way toward
     * home, by no more than a stride, is no leaving.
     */
    private static double leaves(final Route r, final Area area, final Body body) {
        double most = 0;
        double was = 0;
        boolean in = false;
        for (final Leg l : r.legs()) {
            for (int i = 0; i <= 100; i++) {
                final double wide = Math.hypot(l.x0() + (l.x1() - l.x0()) * i / 100 - area.x(), l.z0() + (l.z1() - l.z0()) * i / 100 - area.z());
                final double out = off(area, l, i / 100.0) - area.radius();
                if (in && out > 1e-6 && (wide > was + 1e-9 || out > body.step + 1e-6)) most = Math.max(most, out);
                in |= out <= 0;
                was = wide;
            }
        }
        return most;
    }

    /** How far from its home a point of a leg is, by its share of the way along it. */
    private static double off(final Area area, final Leg l, final double share) {
        final double y = l.under()[(int) Math.round(share * (l.under().length - 1))] / 16.0;
        return off(area, l.x0() + (l.x1() - l.x0()) * share, y, l.z0() + (l.z1() - l.z0()) * share);
    }

    private static double off(final Area area, final double x, final double y, final double z) {
        return Math.sqrt(Math.pow(x - area.x(), 2) + Math.pow(y - area.y(), 2) + Math.pow(z - area.z(), 2));
    }

    /** A wall in the middle: round its south end it is 15 blocks there and back, round its north end 32. The one is 13 from home, the other 10. */
    private static final Lands.Drawn SPLIT = flat((x, y, z) -> x == 24 && z >= 15 && z < 38 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
    private static final Search.Ask ACROSS = ask(16.5, 30.5, 32.5, 30.5);

    @Test
    void whereTheShortestLeadsOutItFindsALongerOneInside() {
        final Area wide = area(24.5, GROUND, 24.5, 17);
        final Route any = find(SPLIT, MAN, ACROSS);
        assertTrue(any.found() && farthest(any, wide) > 13, "the shortest leads round the south end");
        assertEquals(any.legs(), find(SPLIT, MAN, ACROSS.in(wide)).legs(), "which lies inside a wide area, so that this changes nothing");
        for (final double radius : new double[] {14, 13}) { // the south end is inside the edge of the first, but not two blocks inside
            final Area area = area(24.5, GROUND, 24.5, radius);
            final Route in = find(SPLIT, MAN, ACROSS.in(area));
            assertTrue(in.found(), radius + ": " + in.why());
            assertTrue(farthest(in, area) <= radius - 2, radius + ": it leads as far as " + farthest(in, area));
        }
    }

    @Test
    void whereEveryWayLeadsOutItSaysSo() {
        final Lands.Drawn shut = flat((x, y, z) -> x == 24 && z < 38 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Area area = area(24.5, GROUND, 24.5, 14);
        final Route r = find(shut, MAN, ACROSS.in(area));
        assertEquals(Route.Why.KEPT_IN, r.why());
        assertEquals(23.5, r.legs().get(r.legs().size() - 1).x1(), 0.6, "as near as it can come, before the wall");
        assertTrue(farthest(r, area) <= 12, "it leads as far as " + farthest(r, area));
        final Lands.Drawn walled = flat((x, y, z) -> x == 24 && y >= GROUND && y < GROUND + 4 || x < 24 && (z == 20 || z == 34 || x == 12) && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        assertEquals(Route.Why.WALLED_IN, find(walled, MAN, ACROSS.in(area(24.5, GROUND, 24.5, 40))).why(), "nothing of that is the edge's doing");
    }

    /** A goal outside costs next to nothing: it goes to the edge and does not look all over its land for a way out. */
    @Test
    void toAGoalOutsideItGoesAsNearAsItsLandLetsIt() {
        final Area area = area(16.5, GROUND, 24.5, 12);
        for (final double y : new double[] {GROUND, GROUND + 30, GROUND - 12}) {
            final Route r = find(OPEN, MAN, new Search.Ask(12.5, GROUND, 24.5, 44.5, y, 30.5).in(area));
            assertEquals(Route.Why.KEPT_IN, r.why());
            assertTrue(farthest(r, area) <= 10 && farthest(r, area) > 8, "it leads as far as " + farthest(r, area));
            assertTrue(r.legs().get(r.legs().size() - 1).x1() > 24, "to the side where its goal is");
            assertTrue(r.looked() < 40, r.looked() + " places");
        }
        final Route hill = find(flat((x, y, z) -> y >= GROUND && y < GROUND + Math.min(7, x - 16) ? Floors.SOLID : 9), Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done(), new Search.Ask(12.5, GROUND, 24.5, 44.5, GROUND, 24.5).in(area));
        assertTrue(hill.why() == Route.Why.KEPT_IN && hill.looked() < 60, "up a hill at its edge: " + hill.why() + " after " + hill.looked() + " places");
        final Route near = find(OPEN, MAN, new Search.Ask(12.5, GROUND, 24.5, 27.5, GROUND, 24.5, 2, null, null, 20000).in(area));
        assertTrue(near.found(), "one just beyond, whom it can come near enough to");
        assertTrue(farthest(near, area) <= 10, "it leads as far as " + farthest(near, area));
        final Route aside = find(OPEN, MAN, new Search.Ask(8.5, GROUND, 30.5, 27.6, GROUND, 30.5, 3, null, null, 20000).in(area));
        assertTrue(aside.found(), "one it can come near enough to, though the straight line there ends outside");
        assertTrue(farthest(aside, area) <= 10, "it leads as far as " + farthest(aside, area));
        final Route hair = find(OPEN, MAN, new Search.Ask(8.5, GROUND, 30.5, 26.7, GROUND, 30.5, 2, null, null, 20000).in(area));
        assertEquals(Route.Why.KEPT_IN, hair.why(), "near enough in a spot where no place is");
        assertTrue(hair.looked() < 40, hair.looked() + " places");
    }

    @Test
    void fromOutsideItComesInByAnyWayAndThenStaysIn() {
        // a wall before it, outside; one that is open only within its land; and one there whose nearer end is outside
        final Lands.Drawn land = flat((x, y, z) -> (x == 12 && z >= 22 && z < 32 || z == 20 && x < 28 || x == 32 && z >= 12 && z < 34) && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Area area = area(32.5, GROUND, 24.5, 13);
        final Search.Ask ask = ask(8.5, 26.5, 38.5, 16.5);
        final Route any = find(land, MAN, ask);
        assertTrue(any.legs().stream().anyMatch(l -> off(area, l, 1) > 13 && l.x1() > 30), "the shortest leads out of it again");
        final Route r = find(land, MAN, ask.in(area));
        assertTrue(r.found(), r.why().toString());
        boolean in = false;
        for (final Leg l : r.legs()) {
            for (int i = 0; i <= 100; i++) {
                final double off = off(area, l, i / 100.0);
                assertFalse(in && off > 12, "it is in, and goes out to " + off);
                in |= off <= 11;
            }
        }
        assertTrue(in);
        // in by a door, on between two walls, out over the edge again, round the end of the second and in once more
        final Lands.Drawn walls = flat((x, y, z) -> (x == 24 && z != 24 || x == 32 && z > 2) && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Search.Ask through = ask(8.5, 24.5, 38.5, 24.5);
        assertTrue(find(walls, MAN, through).found());
        assertFalse(find(walls, MAN, through.in(area)).found(), "it goes out again to come in elsewhere");
        final Route out = find(OPEN, MAN, ask(8.5, 24.5, 4.5, 24.5).in(area));
        assertFalse(out.found(), "to one outside it finds no way, however near they are");
        assertTrue(!out.legs().isEmpty() && off(area, out.legs().get(out.legs().size() - 1), 1) <= 11, "it leads in all the same");
    }

    /** The last two blocks are dear, not shut: one that was pushed there, or can come home only through there, does; and never over the edge. */
    @Test
    void besideTheEdgeItGoesOnlyWhereItMust() {
        final Area area = area(24.5, GROUND, 24.5, 14);
        final Route pushed = find(flat((x, y, z) -> x == 36 && z == 24 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9), MAN, ask(37.3, 24.5, 24.5, 24.5).in(area));
        assertTrue(pushed.found(), "a post on its home's side shuts it in: " + pushed.why());
        assertTrue(farthest(pushed, area) <= 14, "it leads out to " + farthest(pushed, area));
        // a wall between it and its home, whose one end is 13 blocks from there; the other lies beyond the edge, or 11 blocks from there
        for (final int end : new int[] {0, 14}) {
            final Lands.Drawn wall = flat((x, y, z) -> x == 24 && z >= end && z < 37 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
            final Route r = find(wall, MAN, ask(18.5, 30.5, 30.5, 30.5).in(area));
            assertTrue(r.found(), r.why().toString());
            assertTrue(end == 0 ? farthest(r, area) > 12.5 && farthest(r, area) <= 14 : farthest(r, area) <= 12, "with the other end at " + end + " it leads as far as " + farthest(r, area));
        }
        assertEquals(Route.Why.KEPT_IN, find(OPEN, MAN, ask(24.5, 24.5, 37.5, 24.5).in(area)).why(), "nobody is met there");
    }

    /** Near enough to a goal in the last blocks there may be one place only, on the far side of a wall. */
    @Test
    void forTheOnePlaceThatWillDoItGoesALongWay() {
        final Lands.Drawn wall = flat((x, y, z) -> z == 23 && x >= 26 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Route r = find(wall, MAN, new Search.Ask(38.5, GROUND, 27.5, 45.4, GROUND, 22.5, 1, null, null, 20000).in(area(16.6, GROUND, 23.5, 30)));
        assertTrue(r.found(), r.why() + " after " + r.looked() + " places");
        assertTrue(r.looked() > 200, "that was no long way: " + r.looked() + " places");
    }

    /** Whoever hears that it was kept in waits; one that only ran out of places goes on and looks again. */
    @Test
    void beforeItIsNearTheEdgeItIsNotKeptIn() {
        final Search.Ask far = new Search.Ask(12.5, GROUND, 24.5, 44.5, GROUND, 24.5, 0, null, null, 5).in(area(16.5, GROUND, 24.5, 24));
        assertEquals(Route.Why.TOO_FAR, find(flat((x, y, z) -> x == 20 && z > 10 && z < 40 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9), MAN, far).why());
    }

    /** A straight line between two places inside goes up over a hill whose top is outside. */
    @Test
    void noLineLeadsOverAHillThatRisesOutOfIt() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final Lands.Drawn hill = flat((x, y, z) -> y >= GROUND && y < GROUND + 7 - Math.max(Math.abs(x - 24), Math.abs(z - 24)) ? Floors.SOLID : 9);
        final Search.Ask over = ask(16.5, 24.5, 32.5, 24.5);
        assertEquals(1, find(hill, climber, over).looked(), "straight over it, where nothing keeps it");
        final Area area = area(24.5, GROUND - 10, 24.5, 16);
        final Route r = find(hill, climber, over.in(area));
        assertTrue(r.found(), r.why().toString());
        assertEquals(0, leaves(r, area, climber), "it leads out by so much");
        final Route from = find(hill, climber, ask(10.5, 24.5, 32.5, 24.5).in(area)); // it begins outside, and is in before the hill
        assertTrue(from.found(), from.why().toString());
        assertEquals(0, leaves(from, area, climber), "it is in, and leads out again by so much");
        assertTrue(leaves(find(hill, climber, over), area, climber) > 1, "straight over it, it would");
    }

    /** Over made-up hills and caverns and with every way of going: no way leads out, and where the shortest stays inside there is one. */
    @Test
    void overWildLandNoWayLeadsOut() {
        int kept = 0;
        int found = 0;
        for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : Lands.deep().entrySet()) {
            for (int seed = 1; seed <= 6; seed++) {
                final Lands.Drawn land = kind.getValue().apply(seed);
                final Floors map = Lands.floors(land, Lands.WIDE, 128, Lands.WIDE);
                for (final Body body : List.of(LESHY, MAN)) {
                    final Search.Ask ask = WayTrial.between(land, map, body, seed);
                    if (ask == null) continue;
                    final Search free = new Search(map, body, ask);
                    free.work(Integer.MAX_VALUE);
                    if (!free.route().found()) continue;
                    final double half = Math.sqrt(Math.pow(ask.x1() - ask.x0(), 2) + Math.pow(ask.y1() - ask.y0(), 2) + Math.pow(ask.z1() - ask.z0(), 2)) / 2;
                    for (final double more : new double[] {0.5, 3, 8}) {
                        final Area area = area((ask.x0() + ask.x1()) / 2, (ask.y0() + ask.y1()) / 2, (ask.z0() + ask.z1()) / 2, half + more);
                        final Search s = new Search(map, body, ask.in(area));
                        s.work(Integer.MAX_VALUE);
                        final Route r = s.route();
                        final String what = kind.getKey() + " " + seed + " " + body.name + " with " + more + " more";
                        assertEquals(0, leaves(r, area, body), what + ": it leads out by so much");
                        if (farthest(free.route(), area) <= area.radius() - 2) assertTrue(r.found(), what + ": " + r.why());
                        else kept++;
                        if (r.found()) found++;
                    }
                }
            }
        }
        assertTrue(kept > 10 && found > 30, kept + " ways would have led out and " + found + " were found: too few to show anything");
    }

    /** Two places inside, and between them, across a corner, it would be lifted over two bumps and out over the edge above: that is no step, and no sign that the land has changed. */
    @Test
    void acrossACornerNoStepLeadsOut() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final Area area = area(24.5, GROUND - 20, 24.5, 24); // the ground is inside up to 13.3 blocks off, and a block higher up to 11.6
        for (final boolean other : new boolean[] {true, false}) {
            final Lands.Drawn land = flat((x, y, z) -> {
                if (y == GROUND && (x == 24 && z == 36 || x == 23 && z == 37)) return Floors.SOLID;
                if (x == 22 && z == 37 && y >= GROUND && y < GROUND + 4) return Floors.SOLID; // or it would go over the farther bump straight toward home
                final boolean door = z == 36 || z == 37 || other && z == 12;
                return x == 24 && !door && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9;
            });
            final Search.Ask through = ask(18.5, 30.5, 30.5, 30.5);
            final Route any = find(land, climber, through);
            assertTrue(any.found() && any.legs().stream().anyMatch(l -> l.z1() > 36), "the near door is the shorter way");
            final Route r = find(land, climber, through.in(area));
            assertEquals(other ? Route.Why.NONE : Route.Why.KEPT_IN, r.why());
            assertTrue(farthest(r, area) <= 24, "it leads as far as " + farthest(r, area));
            if (other) assertTrue(r.legs().stream().anyMatch(l -> l.z1() < 14), "it goes by the far one");
        }
    }

    /** Land that is as high at each x as that says, wherever z is. */
    private static Lands.Drawn high(final IntUnaryOperator top) {
        return (x, y, z) -> y < top.applyAsInt(x) ? Floors.SOLID : Lands.AIR;
    }

    /** Up toward its home, a block higher: it is lifted while it is still as far out as it was, and goes on in. The edge lets that pass, but no hill beyond it. */
    @Test
    void towardHomeAStepMayLiftItOverTheTop() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final Search.Ask in = new Search.Ask(24.5, GROUND, 24.5, 16.5, GROUND - 1, 24.5);
        final Area area = area(14.5, GROUND - 20, 24.5, 23);
        final Route r = find(high(x -> x >= 24 || x == 22 ? GROUND : x == 23 ? GROUND + 1 : GROUND - 1), climber, in.in(area));
        assertTrue(r.found(), "both places are inside, by a hand: " + r.why());
        assertTrue(farthest(r, area) > 23 && farthest(r, area) < 23.5, "it comes as far as " + farthest(r, area));
        final Lands.Drawn hill = high(x -> x >= 26 ? GROUND : x >= 23 ? GROUND + 26 - x : x >= 20 ? GROUND + x - 20 : GROUND);
        final Search.Ask over = ask(26.5, 24.5, 16.5, 24.5);
        assertTrue(find(hill, climber, over).found());
        assertEquals(Route.Why.KEPT_IN, find(hill, climber, over.in(area(14.5, GROUND - 20, 24.5, 23.5))).why());
    }

    /** Below its home its land is narrower the lower it is: up and away from home it goes level first, and that is out. */
    @Test
    void awayFromHomeNoStepLeadsOutOnItsWay() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final Lands.Drawn land = (x, y, z) -> y < (x >= 25 || z >= 37 ? GROUND + 1 : GROUND) || x == 24 && z < 37 && y < GROUND + 5 ? Floors.SOLID : Lands.AIR;
        final Search.Ask round = new Search.Ask(18.5, GROUND, 30.5, 30.5, GROUND + 1, 30.5);
        assertTrue(find(land, climber, round.in(area(24.5, GROUND + 20, 24.5, 23.45))).found());
        assertEquals(Route.Why.KEPT_IN, find(land, climber, round.in(area(24.5, GROUND + 20, 24.5, 23.35))).why(), "both places are inside, by a hair");
        final Search.Ask pushed = new Search.Ask(23.5, GROUND, 36.5, 28.5, GROUND + 1, 30.5); // it stands outside, between two walls, and on that step it would be in, and out again
        final Lands.Drawn lane = (x, y, z) -> x == 22 && y < GROUND + 5 ? Floors.SOLID : land.at(x, y, z);
        assertTrue(find(lane, climber, pushed.in(area(24.5, GROUND + 20, 24.5, 23.1))).found());
        assertEquals(Route.Why.KEPT_IN, find(lane, climber, pushed.in(area(24.5, GROUND + 20, 24.5, 22.8))).why());
    }

    /**
     * A block higher toward its home it is outside, by a hand, and one step on it is in again. That way it may go, but no other from there:
     * nor round a wall, however little farther that leads out, nor down on the other side of a ledge.
     */
    @Test
    void whereAStepLiftedItOverTheEdgeItGoesOnlyHomeward() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final double off = Math.hypot(16, 20);
        for (final int until : new int[] {27, 99}) {
            final Lands.Drawn land = (x, y, z) -> y < (x >= 26 ? GROUND : GROUND + 1) || x == 22 && z >= (until == 27 ? 21 : 14) && z <= until && y < GROUND + 6 ? Floors.SOLID : Lands.AIR;
            for (final double x : new double[] {26.35, 26.5}) { // off the grid too: its first place is where it was lifted to
                final Search.Ask home = new Search.Ask(x, GROUND, 24.5, 14.5, GROUND + 1, 24.5);
                final Area area = area(10.5, GROUND - 20, 24.5, x == 26.5 ? off + 0.05 : off - 0.05);
                assertTrue(find(land, climber, home.in(area(10.5, GROUND - 20, 24.5, off + 9))).found());
                final Route r = find(land, climber, home.in(area));
                assertEquals(until == 27 ? Route.Why.NONE : Route.Why.KEPT_IN, r.why(), "from " + x);
                assertEquals(0, leaves(r, area, climber));
                if (!r.legs().isEmpty()) assertTrue(off(area, r.legs().get(r.legs().size() - 1), 1) <= area.radius(), "it ends outside");
            }
        }
        final Body cat = Body.walker("cat", 0.6).pace("run", 0.2, 1.95).step(1).drop(4).done();
        for (final int down : new int[] {0, 3}) { // up beside a wall, along a ledge as long as it leads homeward, and off that
            final Lands.Drawn ledge = (x, y, z) -> {
                if (y < (z >= 25 ? GROUND - down : x >= 26 ? GROUND : GROUND + 1)) return Floors.SOLID;
                return y < GROUND + 6 && (z < 22 || z < 25 && x <= 24 || z >= 23 && z < 25 && x >= 26) ? Floors.SOLID : Lands.AIR;
            };
            final Search.Ask by = new Search.Ask(26.5, GROUND, 22.5, 14.5, GROUND - down, 28.5);
            assertTrue(find(ledge, cat, by.in(area(10.5, GROUND - 20, 24.5, off + 9))).found());
            assertEquals(Route.Why.KEPT_IN, find(ledge, cat, by.in(area(10.5, GROUND - 20, 24.5, off + 0.13))).why(), down + " down");
        }
    }

    /** What ends inside may leave it on the way: past the ledge that it falls from, or up in the air. There it would be taken back, again and again. */
    @Test
    void noFallAndNoLeapGoesOverTheEdgeOnItsWay() {
        final Lands.Drawn ledge = high(x -> x <= 17 ? GROUND : GROUND - 3);
        final Search.Ask down = new Search.Ask(12.5, GROUND, 24.5, 20.5, GROUND - 3, 24.5);
        final Lands.Drawn gap = high(x -> x < 13 ? GROUND - 1 : x == 13 ? GROUND : x < 18 ? 1 : GROUND - Math.min(3, x - 18));
        final Search.Ask over = new Search.Ask(11.5, GROUND - 1, 24.5, 21.5, GROUND - 3, 24.5);
        final Body cat = Body.walker("cat", 0.6).pace("walk", 0.2, 0.9).drop(0).way(new Ways.Down(3, 15)).done();
        final Body frog = Body.walker("frog", 0.6).pace("walk", 0.2, 0.9).step(1).drop(0).way(new Ways.Leap(2, 5, 1, 4, 1, 0.95, (far, up) -> 8 + far * 3)).done();
        one("drop", ledge, MAN, down, 20.3);
        one("down", ledge, cat, down, 20.3);
        one("leap", gap, frog, over, 21);
        final Route home = find(gap, frog, new Search.Ask(21.5, GROUND - 3, 24.5, 11.5, GROUND - 1, 24.5).in(area(14.5, GROUND - 20, 24.5, 21.5)));
        assertTrue(home.found(), "the other way about the leap leads toward its home, and it comes in by itself: " + home.why());
    }

    /** Its home lies high above a trench, the only way round a wall: what it falls into there is outside, though the first step on is in again. */
    @Test
    void noFallEndsBelowTheEdge() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).drop(6).done();
        final Lands.Drawn trench = (x, y, z) -> {
            if (x == 24 && z < 36 && y < GROUND + 5) return Floors.SOLID;
            return y < (z < 36 || x >= 28 ? GROUND : x < 24 ? GROUND - 5 : GROUND - 28 + x) ? Floors.SOLID : Lands.AIR;
        };
        final Search.Ask round = ask(18.5, 30.5, 30.5, 30.5);
        final Route wide = find(trench, climber, round.in(area(24.5, GROUND + 20, 24.5, 28)));
        assertTrue(wide.found() && ways(wide).contains("drop"), wide.why() + " " + ways(wide));
        assertEquals(Route.Why.KEPT_IN, find(trench, climber, round.in(area(24.5, GROUND + 20, 24.5, 27.5))).why());
    }

    private static void one(final String way, final Lands.Drawn land, final Body body, final Search.Ask ask, final double radius) {
        final Route wide = find(land, body, ask.in(area(14.5, GROUND - 20, 24.5, radius + 2)));
        assertTrue(wide.found() && ways(wide).contains(way), way + ", with room for it: " + wide.why() + " " + ways(wide));
        assertEquals(Route.Why.KEPT_IN, find(land, body, ask.in(area(14.5, GROUND - 20, 24.5, radius))).why(), way + ": it ends inside, but goes over the edge");
    }

    /** The drawn blocks themselves say whether a box can be there: nothing of the map or the search is asked. */
    static final class SweptBy {
        static void free(final Lands.Drawn land, final Body body, final Leg l) {
            final double half = body.wide / 2 - 1e-6;
            for (double s = 0; s <= 1; s += 0.01) {
                final double x = l.x0() + (l.x1() - l.x0()) * s;
                final double z = l.z0() + (l.z1() - l.z0()) * s;
                for (int bx = (int) Math.floor(x - half); bx <= Math.floor(x + half); bx++) for (int bz = (int) Math.floor(z - half); bz <= Math.floor(z + half); bz++) {
                    assertEquals(Lands.AIR, land.at(bx, (int) (Math.max(l.y0(), l.y1()) + 1), bz), "a leg through a block at " + x + " " + z);
                }
            }
        }
    }
}
