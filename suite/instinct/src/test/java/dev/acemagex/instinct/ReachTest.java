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
        };
        for (final Body.Maker m : others) assertFalse(toldAfterAMan(m.done(), ask), m.done().name);
        assertFalse(toldAfterAMan(MAN, ask.in(new Area(8.5, GROUND, 24.5, 30, 99, Double.NaN))), "one that keeps to an area");
        assertFalse(toldAfterAMan(MAN, new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5, 0.75, Set.of("walk"), null, 20000)), "one that may only walk now");
        assertTrue(toldAfterAMan(Body.walker("as wide and high, but slow, and hasty", 0.6).pace("run", 0.1, 1.95).turn(4).precision(0).eager(1).search(500).done(), ask));
        final Kept k = new Kept(RIVER);
        k.look(MAN, ask);
        k.look(Body.walker("falls deeper", 0.6).pace("run", 0.2, 1.95).drop(12).done(), ask);
        assertTrue(k.looked > 1000 && k.reaches.kept() == 2, "each has its own");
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

    /** From outside it may go where one that is inside may not: that says nothing to those. */
    @Test
    void whoeverBeganOutsideItsAreaLeavesNothing() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x == 28 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        final Area home = new Area(20.5, GROUND, 24.5, 12, 99, Double.NaN);
        assertFalse(k.look(MAN, ask(4.5, 24.5, 30.5, 24.5).in(home)).found());
        assertEquals(0, k.reaches.kept());
    }

    /** A leap leads only nearer to its goal, so what one with leaps found says nothing of another goal. */
    @Test
    void ofABodyThatLeapsNothingIsKept() {
        final Kept k = new Kept(SearchTest.flat((x, y, z) -> x >= 20 && x < 36 && y > 0 ? Lands.AIR : 9));
        assertFalse(k.look(Bodies.hound(), ask(8.5, 24.5, 40.5, 24.5)).found());
        assertEquals(0, k.reaches.kept());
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
        final Kept k = new Kept(RIVER);
        final One a = new One(k, MAN, ask);
        final One b = new One(k, MAN, ask(40.5, 24.5, 8.5, 24.5));
        for (int i = 0; i < 60; i++) {
            k.tick++;
            a.go(1);
            assertFalse(b.waits(), "on the other bank");
            b.go(1);
        }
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

    /** Over all kinds of land, many asks one after the other: each finds a way where it would have found one alone, and comes as near where not. */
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
                    for (int i = 0; i < 12; i++) {
                        final double[] a = stands(land, random);
                        final double[] b = stands(land, random);
                        if (a == null || b == null) continue;
                        final Search.Ask ask = new Search.Ask(a[0], a[1], a[2], b[0], b[1], b[2], 1 + random.nextInt(3), null, null, 20000, 0.75);
                        final Route would = alone(land, body, ask);
                        if (would.why() == Route.Why.ADRIFT) continue;
                        final Route is = k.look(body, ask);
                        final String where = kind.getKey() + " " + seed + ", " + body.name + ", " + ask;
                        assertEquals(would.found(), is.found(), where + ": " + would.why() + ", and with what is known " + is.why());
                        if (would.found()) continue;
                        vain++;
                        assertEquals(off(would, ask), off(is, ask), 0.75, where);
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
