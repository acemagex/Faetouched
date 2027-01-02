package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Budget;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Reaches;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Scout;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Surface;
import dev.acemagex.instinct.way.Ways;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** What a search that found nothing leaves for the next: that is spared the same look all over its land, and is never told anything wrong. */
class ReachTest {
    private static final int GROUND = 20;
    private static final Body MAN = Bodies.humanoid();
    /** The river that nobody crosses, at x 24 to 26. */
    private static final Lands.Drawn RIVER = SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 ? Lands.AIR : 9);

    /** Land of 48 blocks, which may change, with what is known of it: as a server has it. */
    private static final class Kept {
        final Floors land;
        final Reaches reaches;
        int tick;
        /** Whether the last look was told of the land, and how many places it looked at. */
        boolean told;
        int looked;
        private final Map<Scout, Set<String>> asked = new HashMap<>();

        Kept(final Lands.Drawn drawn) {
            this(SearchTest.map(drawn));
        }

        Kept(final Floors land) {
            this.land = land;
            reaches = new Reaches(land::get, () -> tick);
        }

        Floors whole() {
            return new Floors(land.x0, land.y0, land.z0, land.wide, land.high, land.deep);
        }

        /** Looks on a map of all the land. */
        Route look(final Body body, final Search.Ask ask) {
            return look(body, ask, whole());
        }

        Route look(final Body body, final Search.Ask ask, final Floors map) {
            final long before = reaches.served();
            final Scout s = new Scout(reaches, map, body, ask);
            while (!works(s, map)) {
            }
            told = reaches.served() > before;
            looked = s.looked();
            return s.route();
        }

        /** A little of a look; true once it is done. */
        boolean works(final Scout s, final Floors map) {
            final Search.Now now = s.work(7);
            if (now == Search.Now.WANTS) {
                final int[] w = s.wants();
                assertTrue(asked.computeIfAbsent(s, k -> new HashSet<>()).add(w[0] + " " + w[1] + " " + w[2]), "it asks twice for the same cube");
                final Floors.Cube c = land.get(w[0], w[1], w[2]);
                map.set(w[0], w[1], w[2], c == null ? Floors.Cube.GONE : c);
            }
            return now == Search.Now.DONE;
        }
    }

    @Test
    void whoCameOutOfDeepWaterTellsNobodyWhereThatLed() {
        // the river is three deep, with steps, and dry land lies on both its sides: only one in it already can come to both
        final Lands.Drawn river = SearchTest.flat((x, y, z) -> {
            final int deep = Math.max(0, Math.min(3, Math.min(x - 19, 29 - x)));
            return y >= GROUND || deep == 0 ? 9 : y < GROUND - deep ? Floors.SOLID : Floors.WATER;
        });
        final Kept k = new Kept(river);
        final Search.Ask nowhere = new Search.Ask(24.5, GROUND - 3, 24.5, 24.5, GROUND + 9, 40.5);
        assertTrue(k.look(MAN, nowhere).adrift());
        final Route r = k.look(MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5));
        assertTrue(!k.told && !r.found(), "it was told " + r);
    }

    /** One of many that look at once, each on a map of its own. */
    private static final class One implements Budget.Looks {
        final Kept k;
        final Search.Ask ask;
        final Floors map;
        final Scout scout;
        int turns;

        One(final Kept k, final Body body, final Search.Ask ask) {
            this.k = k;
            this.ask = ask;
            map = k.whole();
            scout = new Scout(k.reaches, map, body, ask);
        }

        @Override
        public boolean go(final long nanos) {
            turns++;
            return k.works(scout, map);
        }

        @Override
        public boolean waits() {
            return scout.waits();
        }
    }

    /** Common creatures come in packs: what one that jumps learnt is told to the next that does, and to no other. */
    @Test
    void whoJumpsIsToldWhatOthersWhoJumpKnow() {
        // two terraces, a block each, and then a wall that nobody comes up
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> y >= GROUND && y < GROUND + (x < 14 ? 0 : x < 24 ? 1 : x < 27 ? 6 : 1) ? Floors.SOLID : 9));
        final Search.Ask there = new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND + 1, 24.5);
        final Route first = k.look(SearchTest.COMMON, there);
        assertFalse(k.told);
        final Route next = k.look(SearchTest.COMMON, there);
        assertTrue(k.told && next.looked() < 60, next.looked() + " places");
        assertEquals(end(first).x1(), end(next).x1(), 1e-6);
        assertTrue(end(next).x1() > 22, "it goes up the first and to the wall: " + next.legs());
        k.look(Body.walker("common", 0.6).pace("run", 0.2, 1.95).step(0.6).done(), there);
        assertFalse(k.told, "one that does not jump comes to other places");
        // two that need as little room at the least: one of them needs more to jump
        k.look(Body.walker("low", 0.6).pace("creep", 0.1, 0.85).pace("run", 0.2, 0.85).step(0.6).jump(1.25).done(), there);
        k.look(Body.walker("stoops", 0.6).pace("creep", 0.1, 0.85).pace("run", 0.2, 1.95).step(0.6).jump(1.25).done(), there);
        assertFalse(k.told, "one that is higher jumps in fewer places");
    }

    /** One comes to look for a way through deep water while it already takes long, or does so from its first turn on: whoever looks after it does not wait for it, and nothing breaks. */
    @Test
    void whoLooksForAWayOutOfDeepWaterIsNobodyToWaitFor() {
        // a lake three deep on one side, with a shoal in it that is one deep; dry land on the other, behind a cliff
        final Lands.Drawn land = SearchTest.flat((x, y, z) -> {
            if (x >= 30) return 9;
            final int deep = x >= 6 && x < 20 && z >= 10 && z < 30 ? 1 : 3;
            return y >= GROUND ? 9 : y < GROUND - deep ? Floors.SOLID : Floors.WATER;
        });
        for (final double x : new double[] {12.5, 26.5}) { // on the shoal, and on the bottom
            for (final int places : new int[] {7, 150}) {
                final Kept k = new Kept(land);
                final Scout first = new Scout(k.reaches, k.land, MAN, new Search.Ask(x, x < 20 ? GROUND - 1 : GROUND - 3, 20.5, x, GROUND + 9, 40.5));
                final Scout second = new Scout(k.reaches, k.land, MAN, new Search.Ask(40.5, GROUND, 20.5, 40.5, GROUND + 9, 40.5));
                int both = 0;
                for (boolean one = false, two = false; !one || !two; ) {
                    k.tick++;
                    if (!one) one = first.work(places) == Search.Now.DONE;
                    if (!two && !second.waits()) two = second.work(places) == Search.Now.DONE;
                    if (!one && !two && second.looked() > 100 && first.looked() > 100) both++;
                }
                assertTrue(both > 0, "they never looked at the same time");
            }
        }
    }

    /** All of them look, so many turns in each tick, until they are done. */
    private static void look(final Kept k, final List<One> all, final int turns) {
        final long[] clock = new long[1];
        final Budget budget = new Budget(() -> clock[0]++, 1);
        all.forEach(budget::add);
        for (int i = 0; budget.waiting() > 0; i++) {
            assertTrue(i < 20000, () -> budget.waiting() + " are never done");
            k.tick++;
            budget.tick(turns);
        }
    }

    private static Search.Ask ask(final double x0, final double z0, final double x1, final double z1) {
        return new Search.Ask(x0, GROUND, z0, x1, GROUND, z1);
    }

    private static Route alone(final Floors land, final Body body, final Search.Ask ask) {
        final Search s = new Search(land, body, ask);
        s.work(Integer.MAX_VALUE);
        return s.route();
    }

    private static Leg end(final Route r) {
        return r.legs().get(r.legs().size() - 1);
    }

    /** How far from its goal a way ends; from where it begins, if it goes nowhere. */
    private static double off(final Route r, final Search.Ask a) {
        if (r.legs().isEmpty()) return Math.sqrt(Math.pow(a.x1() - a.x0(), 2) + Math.pow(a.y1() - a.y0(), 2) + Math.pow(a.z1() - a.z0(), 2));
        return Math.sqrt(Math.pow(a.x1() - end(r).x1(), 2) + Math.pow(a.y1() - end(r).y1(), 2) + Math.pow(a.z1() - end(r).z1(), 2));
    }

    @Test
    void onlyTheFirstLooksAllOverItsLand() {
        final Kept k = new Kept(RIVER);
        final Search.Ask first = ask(8.5, 24.5, 40.5, 24.5);
        final Route r = k.look(MAN, first);
        assertFalse(k.told);
        assertTrue(r.why() == Route.Why.TOO_FAR && r.looked() > 1000, r.why() + " after " + r.looked() + " places");
        for (final Search.Ask next : List.of(first, ask(8.5, 24.5, 40.5, 10.5), ask(3.5, 44.5, 34.5, 30.5), ask(20.2, 5.7, 45.5, 40.5))) {
            final Route now = k.look(MAN, next);
            final Route would = alone(SearchTest.map(RIVER), MAN, next);
            assertTrue(k.told);
            assertEquals(would.why(), now.why());
            assertTrue(now.looked() < 60, now.looked() + " places");
            assertEquals(off(would, next), off(now, next), 1e-6, "it goes as near as it would have gone");
        }
        assertEquals(1, k.reaches.kept(), "all of them know the same");
    }

    @Test
    void whereAWayMayLeadItIsLookedFor() {
        final Lands.Drawn walled = SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 ? Lands.AIR : x == 14 && z > 4 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Kept k = new Kept(walled);
        assertFalse(k.look(MAN, ask(8.5, 24.5, 40.5, 24.5)).found());
        final Search.Ask here = ask(8.5, 40.5, 20.5, 40.5);
        final Route r = k.look(MAN, here);
        assertTrue(k.told && r.found(), "it knows of the land, and that its goal is on it");
        assertEquals(alone(SearchTest.map(walled), MAN, here).legs(), r.legs());
        final Route near = k.look(MAN, new Search.Ask(8.5, GROUND, 24.5, 28.5, GROUND, 24.5, 6, null, null, 20000));
        assertTrue(k.told && near.found(), "a goal over the river that it can come near enough to");
    }

    @Test
    void whoeverIsUnlikeThatBodyLooksForItself() {
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        final Body.Maker[] others = {
            Body.walker("wider", 0.9).pace("run", 0.2, 1.95), Body.walker("higher", 0.6).pace("run", 0.2, 2.5), Body.walker("steps less", 0.6).pace("run", 0.2, 1.95).step(0.6),
            Body.walker("wades more", 0.6).pace("run", 0.2, 1.95).wade(1.8), Body.walker("falls deeper", 0.6).pace("run", 0.2, 1.95).drop(9), Body.walker("climbs", 0.6).pace("run", 0.2, 1.95).way(new Ways.Climb(3, 50)),
            Body.walker("goes along the bottom", 0.6).pace("run", 0.2, 1.95).dives(4), Body.walker("has a foot", 0.6).pace("run", 0.2, 1.95).limb(1, 0, 1, 1, 1),
            Body.walker("swims", 0.6).pace("run", 0.2, 1.95).swim(new Body.Swim(1.25, 0.5, 0.1, 0.1, 150, 1)),
        };
        for (final Body.Maker m : others) assertFalse(toldAfterAMan(m.done(), ask), m.done().name);
        assertFalse(toldAfterAMan(MAN, ask.in(new Area(8.5, GROUND, 24.5, 30, 99, Double.NaN))), "one that keeps to an area");
        assertFalse(toldAfterAMan(MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5, 0.75, Set.of("walk"), null, 20000)), "one that may only walk now");
        assertTrue(toldAfterAMan(Body.walker("as wide and high, but slow, and hasty", 0.6).pace("run", 0.1, 1.95).turn(4).precision(0).eager(1).search(500).done(), ask));
        final Kept k = new Kept(RIVER);
        k.look(MAN, ask);
        k.look(Body.walker("falls deeper", 0.6).pace("run", 0.2, 1.95).drop(12).done(), ask);
        assertTrue(k.looked > 1000 && k.reaches.kept() == 2, "each has its own");
        final Kept wet = new Kept(RIVER);
        final Body dives = Body.walker("goes along the bottom", 0.6).pace("run", 0.2, 1.95).dives(4).done();
        wet.look(dives, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5, 0.75, Set.of("walk", "drop", "jump"), null, 20000));
        wet.look(dives, ask);
        assertFalse(wet.told, "one that may go through water now, by one that may not");
        final Kept high = new Kept(RIVER); // one that dives always has a jump: here both have the same one
        high.look(Body.walker("jumps", 0.6).pace("run", 0.2, 1.95).jump(1.25).done(), ask);
        high.look(Body.walker("jumps, and goes along the bottom", 0.6).pace("run", 0.2, 1.95).jump(1.25).dives(4).done(), ask);
        assertFalse(high.told, "one that goes along the bottom, by one that jumps as high and keeps out of the water");
        final Body.Swim same = new Body.Swim(1.25, 0.5, 0.1, 0.1, 150, 1.25);
        for (final Body.Swim other : new Body.Swim[] {new Body.Swim(0.9, 0.5, 0.1, 0.1, 150, 1.25), new Body.Swim(1.25, 0.5, 0.1, 0.1, 0, 1.25), new Body.Swim(1.25, 0.5, 0.1, 0.1, 150, 0.4), new Body.Swim(1.25, 0.7, 0.1, 0.1, 150, 1.25), new Body.Swim(1.25, 0.5, 0.2, 0.1, 150, 1.25), new Body.Swim(1.25, 0.5, 0.1, 0.2, 150, 1.25), same, null}) {
            final Kept swims = new Kept(RIVER); // all with the same jump, and as deep as they wade where they do not swim
            swims.look(Body.walker("swims", 0.6).pace("run", 0.2, 1.95).jump(1.25).swim(same).done(), ask);
            final Body.Maker m = Body.walker("swims otherwise", 0.6).pace("run", 0.2, 1.95).jump(1.25).wade(1.25);
            swims.look(other == null ? m.done() : m.swim(other).done(), ask);
            assertEquals(other == same, swims.told, "one that swims as " + other + ", by one that swims");
        }
        for (final double under : new double[] {150, Double.MAX_VALUE}) { // how fast it goes says how far its breath takes it, and nothing of one that breathes there
            final Kept swims = new Kept(RIVER);
            for (final double pace : new double[] {0.2, 0.3}) swims.look(Body.walker("swims", 0.6).pace("run", pace, 1.95).swim(new Body.Swim(1.25, 0.5, 0.1, 0.1, under, 1.25)).done(), ask);
            assertEquals(under > 150, swims.told, "a faster one, by one with breath for " + under);
        }
    }

    /** A pool deeper than the first one's map: that one finds no bed in it. The next, whose map goes down to that, is not told so. */
    @Test
    void whereWaterGoesOnUnderTheMapNobodyIsToldThatNoWayLeadsThere() {
        final int rim = 60;
        final Lands.Drawn pool = (x, y, z) -> {
            final boolean in = x >= 20 && x < 30 && z >= 18 && z < 30 && y >= 12;
            return y >= rim ? Lands.AIR : in ? Floors.WATER : Floors.SOLID;
        };
        final Kept k = new Kept(Lands.floors(pool, 48, 80, 48));
        final Body dives = Body.walker("goes along the bottom", 0.6).pace("run", 0.2, 1.95).dives(1).done();
        final Search.Ask over = new Search.Ask(8.5, rim, 24.5, 25.5, 12, 24.5);
        final Floors f = k.land;
        final Route first = k.look(dives, over, new Floors(f.x0, f.y0 + 2, f.z0, f.wide, f.high - 2, f.deep));
        assertTrue(!first.found() && first.why() == Route.Why.TOO_FAR, first.why().toString());
        final Route next = k.look(dives, over);
        assertTrue(next.found(), "told " + k.told + ": " + next.why());
    }

    private static boolean toldAfterAMan(final Body body, final Search.Ask ask) {
        final Kept k = new Kept(RIVER);
        k.look(MAN, ask(8.5, 24.5, 40.5, 24.5));
        k.look(body, ask);
        return k.told;
    }

    /** Within one area they know of one another; the same land with another edge is another land. */
    @Test
    void whoeverKeepsToTheSameAreaIsTold() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> 9));
        final Area home = new Area(24.5, GROUND, 24.5, 14, 99, Double.NaN);
        final Search.Ask out = ask(24.5, 24.5, 24.5, 46.5).in(home);
        assertEquals(Route.Why.KEPT_IN, k.look(MAN, out).why());
        final Kept walled = new Kept(SearchTest.flat((x, y, z) -> x == 28 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        final Search.Ask over = ask(24.5, 24.5, 34.5, 24.5).in(home);
        final Route r = walled.look(MAN, over);
        assertTrue(!r.found() && walled.looked > 300 && walled.reaches.kept() == 1, r.why() + " after " + walled.looked);
        final Route next = walled.look(MAN, ask(20.5, 20.5, 33.5, 24.5).in(home));
        assertTrue(walled.told && walled.looked < 60 && next.why() == r.why(), next.why() + " after " + walled.looked);
        walled.look(MAN, ask(20.5, 20.5, 33.5, 24.5).in(new Area(24.5, GROUND, 24.5, 15, 99, Double.NaN)));
        assertFalse(walled.told, "a larger area");
        final Route beside = walled.look(MAN, ask(20.5, 20.5, 24.5, 46.5).in(home));
        assertTrue(walled.told && beside.why() == Route.Why.KEPT_IN, "a goal outside of it");
        final double far = Math.hypot(end(beside).x1() - 24.5, end(beside).z1() - 24.5);
        assertTrue(far > 10 && far <= 12, "it ends " + far + " from the middle, where a way may end up to two blocks from the edge");
    }

    /** The nearest place that it can come to lies in the last two blocks of its area, where no way ends: it goes to the nearest that will do, and does not look all over its land for a way to the other. */
    @Test
    void ofPlacesBesideTheEdgeItIsNotTold() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x >= 24 && x < 35 && z >= 30 && z < 36 && (x != 30 || z != 34) && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        final Search.Ask in = ask(24.5, 20.5, 30.5, 34.5).in(new Area(24.5, GROUND, 24.5, 14, 99, Double.NaN));
        final Route first = k.look(MAN, in);
        assertTrue(!first.found() && k.looked > 300 && k.reaches.kept() == 1, first.why() + " after " + k.looked);
        final Route next = k.look(MAN, in);
        assertTrue(k.told && k.looked < 60, k.looked + " places");
        assertEquals(off(first, in), off(next, in), 1e-6);
    }

    /** Its floor goes by the land that is read by now, and with more of it that may lie elsewhere. Whoever has read the same is told. */
    @Test
    void whoeverHasReadOtherLandLooksForItself() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x == 28 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        final Surface.Land flat = new Surface.Land() {
            @Override
            public boolean ready(final int cx, final int cz) {
                return true;
            }

            @Override
            public int top(final int x, final int z) {
                return GROUND;
            }
        };
        final Surface surface = new Surface(24.5, 24.5, 14, null);
        for (int i = 0; i < 3; i++) surface.more(flat);
        final Area home = new Area(24.5, GROUND, 24.5, 14, 9, Double.NaN);
        final Search.Ask over = ask(24.5, 24.5, 34.5, 24.5);
        assertFalse(k.look(MAN, over.in(home.on(surface))).found());
        k.look(MAN, over.in(home.on(surface)));
        assertTrue(k.told);
        k.look(MAN, over.in(home.on(new Surface(24.5, 24.5, 14, surface.heights().clone()))));
        assertTrue(k.told, "one that was called in, and has its caller's land");
        final int[] lower = surface.heights().clone();
        for (int i = 0; i < lower.length; i++) if (lower[i] == GROUND) lower[i]--;
        k.look(MAN, over.in(home.on(new Surface(24.5, 24.5, 14, lower))));
        assertFalse(k.told, "one that has read other heights there, as much of them");
        final Scout late = new Scout(k.reaches, SearchTest.map(SearchTest.flat((x, y, z) -> x == 28 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9)), MAN, over.in(home.on(surface)));
        surface.more(flat);
        final long served = k.reaches.served();
        late.work(20);
        assertEquals(served, k.reaches.served(), "more was read before it began to look");
        k.look(MAN, over.in(home));
        assertFalse(k.told, "one whose floor nothing cuts off");
        surface.more(flat);
        k.look(MAN, over.in(home.on(surface)));
        assertFalse(k.told, "more of it is read");
        final int before = k.reaches.kept();
        surface.more(flat);
        final Scout s = new Scout(k.reaches, SearchTest.map(SearchTest.flat((x, y, z) -> x == 28 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9)), MAN, over.in(home.on(surface)));
        assertEquals(Search.Now.LOOKS, s.work(20));
        surface.more(flat);
        assertEquals(Search.Now.DONE, s.work(Integer.MAX_VALUE));
        assertEquals(before, k.reaches.kept(), "more was read while it looked");
    }

    /** A burrow leads into a cliff, down under its floor, and ends there: it looks into it as far as it may, and is told of that; but it stays only where its floor is two blocks off, told or not. */
    @Test
    void ofPlacesBesideTheFloorItIsNotTold() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final Lands.Drawn burrow = SearchTest.flat((x, y, z) -> {
            final int deep = x > 12 && x < 21 ? Math.min(4, x - 12) : 0;
            if (deep > 0 && z >= 28 && z < 33 && y >= GROUND - deep && y < GROUND - deep + 3) return Lands.AIR;
            return x >= 14 && y < GROUND + 5 ? Floors.SOLID : 9;
        });
        final Kept k = new Kept(burrow);
        final Search.Ask in = new Search.Ask(8.5, GROUND, 30.5, 20.5, GROUND - 3, 30.5).in(new Area(24.5, GROUND, 24.5, 22, 3, Double.NaN).on(AreaFloorTest.read(burrow, 48, 48, 24.5, 24.5, 22)));
        int alone = 0;
        for (int i = 0; i < 2; i++) {
            final Route r = k.look(climber, in);
            assertEquals(i > 0, k.told, "it looked at " + k.looked);
            if (i == 0) alone = k.looked;
            else assertTrue(k.looked < alone / 4, "told it goes right to where it can stay, and looks at " + k.looked + " and not at " + alone);
            assertTrue(!r.found() && !r.legs().isEmpty(), r.why().toString());
            assertEquals(GROUND - 1, r.legs().get(r.legs().size() - 1).y1(), "told: " + k.told);
        }
    }

    /** From outside it may go where one that is inside may not: that says nothing to those. */
    @Test
    void whoeverBeganOutsideItsAreaLeavesNothing() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x == 28 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        final Area home = new Area(20.5, GROUND, 24.5, 12, 99, Double.NaN);
        assertFalse(k.look(MAN, ask(4.5, 24.5, 30.5, 24.5).in(home)).found());
        assertEquals(0, k.reaches.kept());
    }

    /** A leap leads only nearer to its goal, so what one with leaps found says nothing of another goal. And how far a move reads over the end of its map nobody knows but the move. */
    @Test
    void ofABodyThatDoesMoreThanWalkNothingIsKept() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x >= 20 && x < 36 && y > 0 ? Lands.AIR : 9));
        for (final Body b : List.of(Bodies.hound(), Body.walker("climbs", 0.6).pace("run", 0.2, 1.95).way(new Ways.Climb(3, 50)).done(), Body.walker("lets itself down", 0.6).pace("run", 0.2, 1.95).way(new Ways.Down(4, 35)).done())) {
            assertFalse(k.look(b, ask(8.5, 24.5, 40.5, 24.5)).found());
            assertEquals(0, k.reaches.kept(), b.name);
        }
    }

    /** Open ground whose map ends to every side, with a tower that nobody gets up to. Whoever sees farther to any of them looks for itself. */
    @Test
    void whoeverSeesFartherToAnySideLooksForItself() {
        for (int side = 0; side < 6; side++) seesFarther(side, MAN, side == 3 ? 46 : 33); // its head, or what is under its feet, is near the end of the map
        seesFarther(3, SearchTest.COMMON, 45); // and who jumps looks a jump higher
    }

    private static void seesFarther(final int side, final Body body, final int ground) {
        final Kept k = new Kept(Lands.floors((x, y, z) -> y < ground || x >= 70 && x < 73 && z >= 70 && z < 73 && y < ground + 9 ? Floors.SOLID : Lands.AIR, 144, 96, 144));
        final Search.Ask up = new Search.Ask(60.5, ground, 60.5, 71.5, ground + 9, 71.5);
        final int[] box = {3, 2, 3, 3, 1, 3};
        assertFalse(k.look(body, up, new Floors(box[0], box[1], box[2], box[3], box[4], box[5])).found());
        assertTrue(k.reaches.kept() == 1 && k.looked > 1000, side + ": " + k.looked);
        k.look(body, up, new Floors(box[0], box[1], box[2], box[3], box[4], box[5]));
        assertTrue(k.told, side + ": the same map");
        final int axis = new int[] {0, 0, 1, 1, 2, 2}[side];
        if (side % 2 == 0) box[axis]--;
        box[axis + 3]++;
        k.look(body, up, new Floors(box[0], box[1], box[2], box[3], box[4], box[5]));
        assertFalse(k.told, "a larger map to side " + side);
    }

    /** A foot that hangs over the end of the map finds no hold, so the last place it can stand on lies well before that. */
    @Test
    void whereAFootHungOverTheEndOfTheMapItMayGoOn() {
        final Kept k = new Kept(Lands.floors((x, y, z) -> y < GROUND || x >= 10 && x < 13 && z > 40 && z < 44 && y < GROUND + 16 || x == 30 && z > 4 && z < 40 && y < GROUND + 4 ? Floors.SOLID : Lands.AIR, 96, 48, 48));
        for (final double[] l : new double[][] {{1.2, 0.6}, {2.5, 1.5}, {4, 0.5}}) {
            final Body b = Body.walker("feet " + l[0] + " ahead", 0.9).pace("run", 0.2, 1.5).limb(l[0], 0.5, l[1], 1, 1).limb(l[0], -0.5, l[1], 1, 1).done();
            assertFalse(k.look(b, new Search.Ask(20.5, GROUND, 20.5, 11.5, GROUND + 16, 42.5), new Floors(0, 0, 0, 3, 3, 3)).found());
            final Route r = k.look(b, ask(20.5, 24.5, 80.5, 24.5), new Floors(0, 0, 0, 6, 3, 3));
            assertTrue(r.found() && !k.told, b.name + ": " + r.why());
        }
    }

    /** With limbs it is not quite certain what is known: so somebody looks anew after a while, however often it is asked for. */
    @Test
    void whatIsKnownOfABodyWithLimbsIsLookedAtAnew() {
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        for (final Body b : List.of(MAN, Body.walker("feet", 0.6).pace("run", 0.2, 1.95).limb(0.5, 0, 0.8, 1, 1).done())) {
            final Kept k = new Kept(RIVER);
            k.look(b, ask);
            for (k.tick = 20; k.tick <= 200; k.tick += 20) {
                k.look(b, ask);
                assertTrue(k.told, b.name + " in tick " + k.tick);
            }
            k.look(b, ask);
            assertEquals(b == MAN, k.told, b.name);
        }
    }

    /** Maps lie no more than 32 cubes wide. */
    @Test
    void whatWouldMakeItsMapTooWideItIsNotTold() {
        final Lands.Drawn way = (x, y, z) -> y < 9 || x >= 315 && x < 318 && y < 20 ? Floors.SOLID : Lands.AIR;
        final Kept k = new Kept(Lands.floors(way, 512, 32, 16));
        final Search.Ask over = new Search.Ask(300.5, 9, 8.5, 330.5, 9, 8.5);
        assertFalse(k.look(MAN, over, new Floors(0, 0, 0, 21, 2, 1)).found());
        assertEquals(1, k.reaches.kept());
        assertFalse(k.look(MAN, over, new Floors(15, 0, 0, 18, 2, 1)).found());
        assertFalse(k.told, "33 cubes");
        assertFalse(k.look(MAN, over, new Floors(15, 0, 0, 17, 2, 1)).found());
        assertTrue(k.told, "32 cubes");
    }

    @Test
    void noMoreThanEightAreKept() {
        final Kept k = new Kept(RIVER);
        for (int i = 0; i < 11; i++) k.look(Body.walker("falls " + (2 + i), 0.6).pace("run", 0.2, 1.95).drop(2 + i).done(), ask(8.5, 24.5, 40.5, 24.5));
        assertEquals(8, k.reaches.kept());
    }

    /** In the same tick in which it was learnt, the land may be another already. */
    @Test
    void whatWasLearntIsHeldAgainstTheLandAtOnce() {
        final Kept k = new Kept(RIVER);
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        k.look(MAN, ask);
        final Floors bridge = SearchTest.map(SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 && (z != 40 || y != GROUND - 1) ? Lands.AIR : 9));
        k.land.set(1, 1, 2, bridge.get(1, 1, 2));
        assertTrue(k.look(MAN, ask).found() && !k.told);
    }

    @Test
    void whoeverBeginsElsewhereLooksForItself() {
        final Kept k = new Kept(RIVER);
        k.look(MAN, ask(8.5, 24.5, 40.5, 24.5));
        final Route back = k.look(MAN, ask(40.5, 24.5, 8.5, 24.5));
        assertTrue(!k.told && back.looked() > 1000, "from the other bank");
        k.look(MAN, ask(40.5, 24.5, 8.5, 24.5));
        assertTrue(k.told && k.looked < 60, "both are known now");
        k.look(MAN, ask(8.5, 24.5, 40.5, 24.5));
        assertTrue(k.told && k.looked < 60);
    }

    /** Beside a thin pane it stands on a column that the others over there stand on too, and yet it is not where they are. */
    @Test
    void whoeverStandsBeyondAThinPaneIsNotWhereTheOthersAre() {
        final Floors land = SearchTest.map(SearchTest.flat((x, y, z) -> 9));
        for (int cz = 0; cz < 3; cz++) {
            final Floors.Maker m = new Floors.Maker();
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                m.add(x, z, 0, 64, Floors.SOLID);
                if (x == 8) m.add(x, z, 64, 128, Floors.SOLID, 0, 0, 1, 16);
                if (x == 14 && cz == 1 && z > 1 && z < 15) m.add(x, z, 64, 128, Floors.SOLID); // on that side, so that no straight line answers
            }
            land.set(1, 1, cz, m.done());
        }
        final Kept k = new Kept(land);
        assertFalse(k.look(MAN, ask(8.5, 24.5, 40.5, 24.5)).found());
        final Route r = k.look(MAN, ask(24.45, 24.5, 40.5, 24.5));
        assertTrue(r.found() && r.looked() > 1, "on its own side: " + r.why() + " after " + r.looked());
    }

    @Test
    void itIsForgottenOnceTheLandIsAnother() {
        final Kept k = new Kept(RIVER);
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        k.look(MAN, ask);
        k.look(MAN, ask);
        assertTrue(k.told);
        final Floors bridge = SearchTest.map(SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 && (z != 40 || y != GROUND - 1) ? Lands.AIR : 9));
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++) {
            if (!k.land.get(x, y, z).same(bridge.get(x, y, z))) k.land.set(x, y, z, bridge.get(x, y, z));
        }
        k.tick = 10; // it is taken as good for so long
        final Route r = k.look(MAN, ask);
        assertTrue(!k.told && r.found(), "over the bridge: " + r.why());
        assertEquals(0, k.reaches.kept());
    }

    /** Cubes that a search never read are no matter to it. */
    @Test
    void landThatItNeverSawMayChange() {
        final Kept k = new Kept(RIVER);
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        k.look(MAN, ask);
        k.land.set(2, 2, 2, new Floors.Maker().add(3, 3, 0, 16, Floors.SOLID).done());
        k.tick = 10;
        k.look(MAN, ask);
        assertTrue(k.told);
        k.tick = 5000;
        k.look(MAN, ask);
        assertFalse(k.told, "nobody asked for so long");
    }

    @Test
    void whatChangesWhileItLooksIsNotKept() {
        final Kept k = new Kept(RIVER);
        final Floors map = SearchTest.map(RIVER);
        final Scout s = new Scout(k.reaches, map, MAN, ask(8.5, 24.5, 40.5, 24.5));
        s.work(100);
        map.set(0, 1, 0, new Floors.Maker().add(3, 3, 0, 16, Floors.SOLID).done());
        assertEquals(Search.Now.DONE, s.work(Integer.MAX_VALUE));
        assertEquals(0, k.reaches.kept());
        k.look(MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5, 0.75, null, null, 300));
        assertEquals(0, k.reaches.kept(), "it looked at no more than 300 places, and there are others");
        k.look(MAN, ask(8.5, 24.5, 20.5, 24.5));
        assertEquals(0, k.reaches.kept(), "it found a way");
        k.look(MAN, ask(8.5, 24.5, 40.5, 24.5));
        assertEquals(1, k.reaches.kept());
    }

    @Test
    void ofAPackThatAsksAtOnceOneLooksAndTheOthersWait() {
        final Kept k = new Kept(RIVER);
        final List<One> all = new ArrayList<>();
        for (int i = 0; i < 20; i++) all.add(new One(k, MAN, ask(3.5 + i % 5 * 4, 6.5 + i / 5 * 11, 40.5, 24.5)));
        look(k, all, 33);
        int flood = 0;
        int sum = 0;
        for (final One o : all) {
            final Route would = alone(SearchTest.map(RIVER), MAN, o.ask);
            assertEquals(would.why(), o.scout.route().why());
            assertEquals(off(would, o.ask), off(o.scout.route(), o.ask), 1e-6);
            flood = Math.max(flood, would.looked());
            sum += o.scout.looked();
        }
        assertTrue(sum < 20 * 250 + flood, sum + " places, and one alone looks at " + flood);
        assertTrue(sum >= 19 * 100 + flood, sum + " places: each of the others looked at a hundred before it waited, and that counts");
        assertEquals(1, k.reaches.kept());
    }

    /** Whoever waits goes on once the other is stopped, or has no turn any more, or found a way of its own: nothing is learnt then. */
    @Test
    void nobodyWaitsInVain() {
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        for (final String how : List.of("stopped", "no turn")) {
            final Kept k = new Kept(RIVER);
            final One a = new One(k, MAN, ask);
            final One b = new One(k, MAN, ask(6.5, 26.5, 40.5, 24.5));
            for (int i = 0; i < 60; i++) {
                k.tick++;
                a.go(1);
                if (!b.waits()) b.go(1);
            }
            assertTrue(b.waits() && !a.waits(), "the first never waits");
            if (how.equals("stopped")) {
                a.scout.stop();
                assertFalse(b.waits(), "in the same tick");
            } else {
                k.tick += 4;
                assertTrue(b.waits(), "it may have to wait for its turn a little");
                k.tick++;
            }
            assertFalse(b.waits(), how);
            while (!b.go(1)) assertFalse(b.waits());
            assertEquals(Route.Why.TOO_FAR, b.scout.route().why());
        }
        for (final Search.Ask other : List.of(ask(40.5, 24.5, 8.5, 24.5), ask(6.5, 26.5, 40.5, 34.5))) { // on the other bank; and another goal: its way may be there
            final Kept k = new Kept(RIVER);
            final One a = new One(k, MAN, ask);
            final One b = new One(k, MAN, other);
            for (int i = 0; i < 60; i++) {
                k.tick++;
                a.go(1);
                assertFalse(b.waits(), other + "");
                b.go(1);
            }
        }
    }

    /** What is learnt it hears at once, though a third one is still at it; and once it knows that a way is there it waits for nobody. */
    @Test
    void whoeverWaitsHearsWhatIsNew() {
        final Lands.Drawn walled = SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 ? Lands.AIR : x == 14 && z > 2 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Kept k = new Kept(walled);
        final Search.Ask round = ask(10.5, 44.5, 18.5, 44.5); // a long way, over land that others know
        final One a = new One(k, MAN, round);
        final One b = new One(k, MAN, ask(9.5, 43.5, 18.5, 43.5));
        for (int i = 0; i < 40; i++) {
            k.tick++;
            a.go(1);
            if (!b.waits()) b.go(1);
        }
        assertTrue(b.waits() && !b.scout.route().found());
        assertFalse(k.look(MAN, ask(10.5, 43.5, 40.5, 24.5)).found());
        k.tick++;
        a.go(1);
        assertFalse(b.waits(), "something was learnt");
        for (boolean done = false; !done; ) {
            done = b.go(1);
            k.tick++;
            if (!done) a.go(1);
            assertFalse(b.waits(), "it knows that a way is there");
        }
        assertTrue(b.scout.route().found());
    }

    /** Two whose goals lie over a long wall: both find their way round, though one waited for the other. */
    @Test
    void whoeverWaitedForOneThatFoundItsWayFindsItsOwn() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x == 24 && z > 2 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        final List<One> all = new ArrayList<>();
        for (int i = 0; i < 6; i++) all.add(new One(k, MAN, ask(18.5 - i, 40.5 - i, 30.5 + i, 40.5)));
        look(k, all, 5);
        int turns = 0;
        for (final One o : all) {
            assertTrue(o.scout.route().found(), o.scout.route().why() + "");
            assertEquals(alone(SearchTest.map(SearchTest.flat((x, y, z) -> x == 24 && z > 2 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9)), MAN, o.ask).legs(), o.scout.route().legs());
            turns += o.turns;
        }
        assertTrue(turns > 0 && k.reaches.kept() == 0);
    }

    /** Where the map ended it may go on: whoever sees farther to that side looks for itself, and whoever sees less does not. */
    @Test
    void whereAMapWasCutOffALargerOneLooksAnew() {
        final Lands.Drawn long_ = SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 && z < 90 ? Lands.AIR : 9); // the river has a source
        final Kept k = new Kept(Lands.floors(long_, 48, 48, 112));
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        assertFalse(k.look(MAN, ask, new Floors(0, 0, 0, 3, 3, 4)).found());
        assertFalse(k.look(MAN, ask, new Floors(0, 0, 0, 3, 3, 3)).found());
        assertTrue(k.told, "a smaller one");
        final Route far = k.look(MAN, ask(8.5, 24.5, 40.5, 60.5), new Floors(0, 0, 0, 3, 3, 3));
        assertTrue(k.told && end(far).z1() > 55, "it goes over land that its own map did not hold, to z " + end(far).z1());
        assertFalse(k.look(MAN, ask, new Floors(0, 0, 0, 3, 3, 5)).found());
        assertFalse(k.told, "a larger one");
        assertEquals(1, k.reaches.kept(), "which takes the place of the first");
        final Route r = k.look(MAN, ask, new Floors(0, 0, 0, 3, 3, 7));
        assertTrue(!k.told && r.found(), "round its source: " + r.why());
    }

    /** One that saw less, and is done later, leaves what is known in its place. */
    @Test
    void whatKnowsLessDoesNotTakeThePlaceOfWhatKnowsMore() {
        final Kept k = new Kept(Lands.floors(SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 ? Lands.AIR : 9), 48, 48, 80));
        final Search.Ask ask = ask(8.5, 24.5, 40.5, 24.5);
        final Scout small = new Scout(k.reaches, filled(k.land, new Floors(0, 0, 0, 3, 3, 3)), MAN, ask);
        assertEquals(Search.Now.LOOKS, small.work(20));
        assertFalse(k.look(MAN, ask, new Floors(0, 0, 0, 3, 3, 5)).found());
        assertEquals(Search.Now.DONE, small.work(Integer.MAX_VALUE));
        assertEquals(2, k.reaches.kept());
        k.look(MAN, ask, new Floors(0, 0, 0, 3, 3, 5));
        assertTrue(k.told);
    }

    @Test
    void whereNobodyLooksAnyMoreNothingIsHeld() {
        final Kept k = new Kept(RIVER);
        k.look(MAN, ask(8.5, 24.5, 40.5, 24.5));
        k.tick = 1000;
        k.reaches.tidies();
        assertTrue(k.reaches.kept() == 1 && k.reaches.size() > 0);
        k.tick = 1300;
        k.reaches.tidies();
        assertTrue(k.reaches.kept() == 0 && k.reaches.size() == 0);
    }

    /** Down in a pit it knows of the pit, though it might have come there from all over the land. */
    @Test
    void whoeverFellIntoAPitKnowsThatItLeadsNowhere() {
        final Lands.Drawn pit = SearchTest.flat((x, y, z) -> x >= 24 && x < 27 && y > 8 || x >= 10 && x < 16 && z >= 20 && z < 26 && y >= GROUND - 3 ? Lands.AIR : 9);
        final Kept k = new Kept(pit);
        k.look(MAN, ask(4.5, 24.5, 40.5, 24.5));
        final Search.Ask in = new Search.Ask(12.5, GROUND - 3, 22.5, 40.5, GROUND, 24.5);
        final Route first = k.look(MAN, in);
        assertEquals(off(alone(SearchTest.map(pit), MAN, in), in), off(first, in), 1e-6, "what is known tells it of land that it can't come to any more");
        final Route next = k.look(MAN, in);
        assertTrue(k.told && k.looked < 12, k.looked + " places");
        assertEquals(off(first, in), off(next, in), 1e-6);
        k.look(MAN, ask(4.5, 24.5, 40.5, 24.5));
        assertTrue(k.told && k.looked < 60 && k.reaches.kept() == 2, "and up there they know of all of it still");
    }

    /** Others know the land about a pit, and that a goal up there is on it. For those who sit in the pit that is no way: they look over it once, not each for itself. */
    @Test
    void thoseInAPitDoNotTakeTheLandAboveForAWay() {
        final Lands.Drawn pit = SearchTest.flat((x, y, z) -> x >= 3 && x < 45 && z >= 3 && z < 32 && y >= GROUND - 3 ? Lands.AIR : x >= 40 && x < 43 && z >= 40 && z < 43 && y < GROUND + 9 ? Floors.SOLID : 9);
        final Kept k = new Kept(pit);
        assertFalse(k.look(MAN, new Search.Ask(8.5, GROUND, 40.5, 41.5, GROUND + 9, 41.5)).found());
        assertEquals(1, k.reaches.kept());
        final List<One> all = new ArrayList<>();
        for (int i = 0; i < 12; i++) all.add(new One(k, MAN, new Search.Ask(8.5 + i % 4 * 4, GROUND - 3, 8.5 + i / 4 * 4, 24.5, GROUND, 40.5)));
        look(k, all, 33);
        int sum = 0;
        int flood = 0;
        for (final One o : all) {
            final Route would = alone(SearchTest.map(pit), MAN, o.ask);
            assertEquals(would.why(), o.scout.route().why());
            flood = Math.max(flood, would.looked());
            sum += o.scout.looked();
        }
        assertTrue(flood > 1000, "it is a small pit: " + flood);
        assertTrue(sum < flood + 12 * 250, sum + " places, and one alone looks at " + flood);
    }

    /** Something is learnt in every tick, of other bodies: whoever knows that its goal is on the land about it looks on, and not through that land each time. */
    @Test
    void newsOfOthersDoesNotKeepItFromLooking() {
        final Lands.Drawn pit = SearchTest.flat((x, y, z) -> {
            if (x >= 3 && x < 33 && z >= 3 && z < 33 && y >= GROUND - 3) return Lands.AIR;
            final boolean pillar = x >= 72 && x < 75 && z >= 72 && z < 75 && y < GROUND + 9;
            final boolean pen = x >= 54 && x < 60 && z >= 54 && z < 60 && (x == 54 || x == 59 || z == 54 || z == 59) && y < GROUND + 5;
            return pillar || pen ? Floors.SOLID : 9;
        });
        final Floors land = Lands.floors(pit, 80, 48, 80); // so wide that looking through it takes several turns
        final Search.Ask up = new Search.Ask(8.5, GROUND - 3, 8.5, 36.5, GROUND, 36.5);
        final int[] turns = new int[2];
        for (int news = 0; news < 2; news++) {
            final Kept k = new Kept(land);
            assertFalse(k.look(MAN, new Search.Ask(68.5, GROUND, 8.5, 73.5, GROUND + 9, 73.5)).found());
            final One a = new One(k, MAN, up);
            for (boolean done = false; !done; done = a.go(1)) {
                k.tick++;
                if (news == 0 || a.scout.looked() < 150) continue; // it listens once it takes long
                final Body other = Body.walker("other", 0.5 + k.tick * 0.0001).pace("run", 0.2, 1.95).done();
                assertFalse(k.look(other, new Search.Ask(56.5, GROUND, 56.5, 40.5, GROUND, 56.5)).found());
                assertFalse(k.told, "nothing is learnt in this tick");
            }
            assertFalse(a.scout.route().found());
            turns[news] = a.turns;
        }
        assertEquals(turns[0], turns[1], "turns without news and with it");
    }

    /** Over four kinds of land, for bodies without limbs, on whole maps and on small ones: each finds a way where it would have found one alone, and comes as near where not. */
    @Test
    void overWildLandItIsNeverToldAnythingWrong() {
        final Map<String, IntFunction<Lands.Drawn>> kinds = Map.of("terraces", seed -> Lands.drawn(Lands.trial().get("terraces 3 high").apply(seed)), "houses", Lands::houses,
                "fences", Lands::fences, "overhangs", Lands.deep().get("overhangs and a stream"));
        int served = 0;
        int vain = 0;
        for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : kinds.entrySet()) {
            for (int seed = 1; seed <= 4; seed++) {
                final Floors land = Lands.floors(kind.getValue().apply(seed), 64, 112, 64);
                final Kept k = new Kept(land);
                final Random random = new Random(seed * 31L);
                for (final Body body : List.of(MAN, Body.walker("hound", 0.9).pace("gallop", 0.35, 0.95).done())) {
                    for (int i = 0; i < 20; i++) {
                        final double[] a = stands(land, random);
                        final double[] b = stands(land, random);
                        if (a == null || b == null) continue;
                        final Search.Ask ask = new Search.Ask(a[0], a[1], a[2], b[0], b[1], b[2], 1 + random.nextInt(3), null, null, 20000, 0.75);
                        final Floors map = i % 2 == 0 ? k.whole() : about(land, a, b);
                        final Route would = alone(filled(land, map), body, ask);
                        if (would.why() == Route.Why.ADRIFT) continue;
                        final Route is = k.look(body, ask, map);
                        final String where = kind.getKey() + " " + seed + ", " + body.name + ", " + ask;
                        assertTrue(is.found() || !would.found(), where + ": " + would.why() + ", and with what is known " + is.why());
                        if (is.found()) continue;
                        vain++;
                        if (i % 2 == 0) assertEquals(off(would, ask), off(is, ask), 0.75, where);
                        else assertTrue(off(is, ask) < off(would, ask) + 0.75, where + ": it knows of more land than its own map holds, and comes less near");
                        if (k.told) served++;
                    }
                }
            }
        }
        assertTrue(vain > 60 && served > vain / 3, "it shows little: " + served + " of " + vain + " that found nothing knew it");
    }

    /** The same of many that ask at once, so that some begin anew in the middle of their look. */
    @Test
    void overWildLandAPackIsNeverToldAnythingWrong() {
        int vain = 0;
        int waited = 0;
        for (final IntFunction<Lands.Drawn> kind : List.<IntFunction<Lands.Drawn>>of(seed -> Lands.drawn(Lands.trial().get("terraces 3 high").apply(seed)), Lands::houses, Lands.deep().get("overhangs and a stream"))) {
            for (int seed = 1; seed <= 3; seed++) {
                final Floors land = Lands.floors(kind.apply(seed), 64, 112, 64);
                final Random random = new Random(seed * 17L);
                for (int round = 0; round < 6; round++) {
                    final Kept k = new Kept(land);
                    final double[] b = stands(land, random);
                    if (b == null) continue;
                    final List<One> all = new ArrayList<>();
                    for (int i = 0; i < 10; i++) {
                        final double[] a = stands(land, random);
                        if (a != null) all.add(new One(k, MAN, new Search.Ask(a[0], a[1], a[2], b[0], b[1], b[2], 1.5, null, null, 20000, 0.75)));
                    }
                    look(k, all, 33);
                    for (final One o : all) {
                        final Route would = alone(land, MAN, o.ask);
                        assertEquals(would.found(), o.scout.route().found(), o.ask + ": " + would.why() + ", and in a pack " + o.scout.route().why());
                        if (would.found() || would.why() == Route.Why.ADRIFT) continue;
                        assertEquals(off(would, o.ask), off(o.scout.route(), o.ask), 0.75, o.ask + "");
                        vain++;
                        if (would.looked() > 300 && o.scout.looked() > 100 && o.scout.looked() < would.looked()) waited++;
                    }
                }
            }
        }
        assertTrue(vain > 100 && waited > 30, "it shows little: " + waited + " of " + vain + " that found nothing were told of it as they looked");
    }

    /** The same map with all its cubes. */
    private static Floors filled(final Floors land, final Floors map) {
        final Floors full = new Floors(map.x0, map.y0, map.z0, map.wide, map.high, map.deep);
        for (int y = map.y0; y < map.y0 + map.high; y++) for (int z = map.z0; z < map.z0 + map.deep; z++) for (int x = map.x0; x < map.x0 + map.wide; x++) full.set(x, y, z, land.get(x, y, z));
        return full;
    }

    /** A map that ends at the cubes of both places. */
    private static Floors about(final Floors land, final double[] a, final double[] b) {
        final int[] least = new int[3];
        final int[] many = new int[3];
        for (int i = 0; i < 3; i++) {
            least[i] = (int) Math.min(a[i], b[i]) >> 4;
            many[i] = ((int) Math.max(a[i], b[i]) >> 4) - least[i] + 1;
        }
        least[1] = Math.max(0, least[1] - 1); // under its feet and over its head
        many[1] = Math.min(land.high - least[1], many[1] + 2);
        return new Floors(least[0], least[1], least[2], many[0], many[1], many[2]);
    }

    /** The highest ground somewhere. */
    private static double[] stands(final Floors land, final Random random) {
        final int x = 4 + random.nextInt(56);
        final int z = 4 + random.nextInt(56);
        final int[][] floors = land.of(x, z);
        if (floors.length == 0) return null;
        final int[] f = floors[random.nextInt(floors.length)];
        return f[1] < 32 ? null : new double[] {x + 0.5, f[0] / 16.0, z + 0.5};
    }

}
