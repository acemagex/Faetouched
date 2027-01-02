package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.tool.Trip;
import dev.acemagex.instinct.tool.WayTrial;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import java.util.List;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** One that swims: where its way leads through water, and that it comes there by that, over drawn water that the map has no part in. */
class SwimTest {
    private static final int GROUND = 20;
    /** As high as somebody, with a stride of a block. */
    private static final Body TALL = body("tall", 0.6, 1.8, 1, 0, 1.25, 150, 1);
    /** A low one with the stride of the game's own, which jumps. */
    private static final Body LOW = body("low", 0.9, 0.9, 0.6, 1.25, 0.6, 150, 1.25);
    private static final Body WIDE = body("wide", 1.9, 2.4, 1, 0, 1.5, 150, 1);

    private static Body body(final String name, final double wide, final double high, final double step, final double jump, final double draft, final double under, final double out) {
        return Body.walker(name, wide).pace("walk", 0.1, high).pace("run", 0.2, high).step(step).jump(jump).swim(new Body.Swim(draft, 0.5, 0.1, 0.1, under, out)).done();
    }

    private static Body under(final double ticks) {
        return body("for " + ticks, 0.6, 1.8, 1, 0, 1.25, ticks, 1);
    }

    /** A lake from x 14 to 33 with sheer banks, so deep, its top so far beneath the ground; over it and in it what {@code more} says, 9 for nothing. */
    private static Lands.Drawn lake(final int deep, final int low, final Lands.Drawn more) {
        return SearchTest.flat((x, y, z) -> {
            final int m = more.at(x, y, z);
            if (m != 9) return m;
            if (x < 14 || x > 33 || y >= GROUND || y < GROUND - low - deep) return 9;
            return y >= GROUND - low ? Lands.AIR : Floors.WATER;
        });
    }

    private static final Lands.Drawn NO_MORE = (x, y, z) -> 9;

    /** The same land with all its water running. */
    private static Lands.Drawn runs(final Lands.Drawn land) {
        return (x, y, z) -> land.at(x, y, z) == Floors.WATER ? Floors.STREAM : land.at(x, y, z);
    }

    private static Search.Ask over() {
        return new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 24.5);
    }

    private static Route find(final Lands.Drawn land, final Body body, final Search.Ask ask) {
        final Search s = new Search(SearchTest.map(land), body, ask);
        assertEquals(Search.Now.DONE, s.work(Integer.MAX_VALUE));
        return s.route();
    }

    private static List<String> ways(final Route r) {
        return r.legs().stream().map(l -> l.way().name).distinct().toList();
    }

    private static double ticks(final Route r, final String way) {
        return r.legs().stream().filter(l -> l.way().name.equals(way)).mapToDouble(Leg::ticks).sum();
    }

    /** Looks for the way, and goes it: it comes there, runs into nothing, and floats nowhere but in water. */
    private static Trip goes(final Lands.Drawn land, final Body body, final Search.Ask ask) {
        final Route r = find(land, body, ask);
        assertTrue(r.found(), body.name + ": " + r.why());
        final Trip t = new Trip(land, body, ask.x0(), ask.y0(), ask.z0(), -90);
        assertEquals(Follower.Now.THERE, t.follow(SearchTest.map(land), ask, r), () -> body.name + " " + t.why + " at " + t.x + " " + t.y + " " + t.z + " by " + r.legs());
        final String said = body.name + ": " + t.bumps + " bumps, " + t.inside + " inside, " + t.dry + " dry, by " + r.legs();
        assertEquals(0, t.inside + t.dry + t.harmed, said);
        assertTrue(t.bumps < 8, said);
        assertTrue(t.ticks < 1.6 * r.ticks() + 60, () -> t.ticks + " ticks, not " + r.ticks() + ", by " + r.legs());
        return t;
    }

    // ---- over it ----

    @Test
    void itSwimsOverALakeAndOutAtTheBank() {
        for (final Body b : List.of(TALL, LOW, WIDE)) {
            final Lands.Drawn lake = lake(6, 0, NO_MORE);
            final Route r = find(lake, b, over());
            assertTrue(ways(r).contains("swim"), () -> b.name + ": " + r.why() + " " + r.legs());
            assertTrue(ticks(r, "swim") > 15 / 0.1, r.legs().toString());
            assertFalse(ways(r).contains("under"), r.legs().toString());
            final Trip t = goes(lake, b, over());
            assertEquals(GROUND, t.y, b.name);
            assertEquals(0, t.longest, b.name + " had its eyes under water");
        }
    }

    @Test
    void whoDoesNotSwimFindsNoWayThere() {
        assertFalse(find(lake(6, 0, NO_MORE), Body.walker("dry", 0.6).pace("run", 0.2, 1.8).done(), over()).found());
    }

    /** What is there only for water costs nothing where there is none: the same places looked at, and the same way. */
    @Test
    void onDryLandItGoesAsOneThatDoesNotSwim() {
        final Body dry = Body.walker("tall", 0.6).pace("walk", 0.1, 1.8).pace("run", 0.2, 1.8).step(1).done();
        int ways = 0;
        for (final IntFunction<Lands.Heights> kind : Lands.trial().values()) {
            for (int seed = 1; seed <= 12; seed++) {
                final Lands.Heights h = kind.apply(seed);
                final Floors map = Lands.floors(h, 112);
                final Search[] s = new Search[2];
                for (int i = 0; i < 2; i++) {
                    final Body b = i == 0 ? dry : TALL;
                    s[i] = new Search(map, b, WayTrial.across(h, seed).as(b));
                    s[i].work(Integer.MAX_VALUE);
                }
                assertEquals(s[0].looked(), s[1].looked());
                assertEquals(s[0].route().legs().toString(), s[1].route().legs().toString());
                if (s[0].route().found()) ways++;
            }
        }
        assertTrue(ways > 30, ways + " ways");
    }

    /** That water runs is nothing to those who do not swim. */
    @Test
    void whoDoesNotSwimTakesRunningWaterForWater() {
        int asked = 0;
        for (int seed = 1; seed <= 12; seed++) {
            final Lands.Drawn land = Lands.lakes(seed);
            final Floors still = Lands.floors((x, y, z) -> land.at(x, y, z) == Floors.STREAM ? Floors.WATER : land.at(x, y, z), Lands.WIDE, 112, Lands.WIDE);
            final Floors runs = Lands.floors(runs(land), Lands.WIDE, 112, Lands.WIDE);
            final Floors falls = Lands.floors((x, y, z) -> land.at(x, y, z) == Floors.STREAM ? Floors.FALLS : land.at(x, y, z), Lands.WIDE, 112, Lands.WIDE);
            for (final Body b : List.of(Bodies.humanoid(), Bodies.leshy(), Body.walker("diver", 0.8).pace("run", 0.3, 0.95).step(1).dives(4).done())) {
                final Search.Ask ask = WayTrial.between(land, still, b, seed);
                if (ask == null) continue;
                final Search first = new Search(still, b, ask.as(b));
                first.work(Integer.MAX_VALUE);
                for (final Floors other : List.of(runs, falls)) {
                    final Search s = new Search(other, b, ask.as(b));
                    s.work(Integer.MAX_VALUE);
                    assertEquals(first.looked(), s.looked(), b.name + " on " + seed);
                    assertEquals(first.route().legs().toString(), s.route().legs().toString(), b.name + " on " + seed);
                    asked++;
                }
            }
        }
        assertTrue(asked > 40, asked + " asked");
    }

    @Test
    void itGoesRoundWhereThatIsSooner() {
        final Lands.Drawn lake = lake(6, 0, (x, y, z) -> y < GROUND && z > 30 ? Floors.SOLID : 9);
        final Route r = find(lake, TALL, over());
        assertEquals(List.of("walk"), ways(r), "20 blocks at half its pace are longer than 7 to the side");
        final Lands.Drawn far = lake(6, 0, (x, y, z) -> y < GROUND && z > 46 ? Floors.SOLID : 9);
        assertTrue(ways(find(far, TALL, over())).contains("swim"));
    }

    @Test
    void itComesOutWhereTheBankIsNoHigherThanItCan() {
        for (final Body b : List.of(TALL, LOW)) {
            for (int low = 0; low <= 1; low++) assertEquals(GROUND, goes(lake(6, low, NO_MORE), b, over()).y, b.name + " out of water " + low + " beneath the bank");
            assertFalse(find(lake(6, 2, NO_MORE), b, over()).found(), b.name);
        }
        final Body weak = body("weak", 0.6, 1.8, 0.6, 0, 1.25, 150, 0.4);
        assertTrue(find(lake(6, 0, NO_MORE), weak, over()).found());
        assertFalse(find(lake(6, 1, NO_MORE), weak, over()).found());
    }

    @Test
    void whereItIsShallowItWades() {
        for (int deep = 1; deep <= 3; deep++) {
            final Route r = find(lake(deep, 0, NO_MORE), TALL, over());
            assertEquals(deep > 1, ways(r).contains("swim"), deep + " deep: " + r.legs());
            goes(lake(deep, 0, NO_MORE), TALL, over());
            goes(lake(deep, 0, NO_MORE), LOW, over());
        }
        // down a beach, and up another
        final Lands.Drawn beach = lake(6, 0, (x, y, z) -> x >= 14 && x <= 33 && y < GROUND && y < GROUND - Math.min(x - 13, 34 - x) ? Floors.SOLID : 9);
        final Route r = find(beach, TALL, over());
        assertTrue(ways(r).containsAll(List.of("walk", "wade", "swim")), r.legs().toString());
        goes(beach, TALL, over());
        goes(beach, WIDE, over());
    }

    @Test
    void waterThatRunsCountsTwice() {
        // round it are some 190 ticks more than straight over the ground, and swimming takes 100 more: still it goes through, and where that runs round
        final Lands.Drawn way = (x, y, z) -> y < GROUND && z > 42 ? Floors.SOLID : 9;
        assertTrue(ways(find(lake(6, 0, way), TALL, over())).contains("swim"));
        final Lands.Drawn river = lake(6, 0, (x, y, z) -> way.at(x, y, z) == 9 && x >= 14 && x <= 33 && y < GROUND && y >= GROUND - 6 ? Floors.STREAM : way.at(x, y, z));
        assertEquals(List.of("walk"), ways(find(river, TALL, over())));
        // beside still water it takes that
        final Lands.Drawn half = lake(6, 0, (x, y, z) -> x >= 16 && x <= 31 && y < GROUND && y >= GROUND - 6 && z < 28 ? Floors.STREAM : 9);
        final Route beside = find(half, TALL, over());
        assertTrue(beside.legs().stream().anyMatch(l -> l.z1() > 28), beside.legs().toString());
        goes(half, TALL, over());
    }

    /** Water that falls carries nobody: it goes through that on foot, sets out beneath it, and floats at the foot of it and not up there. */
    @Test
    void waterThatFallsIsNoneToIt() {
        final Lands.Drawn curtain = SearchTest.flat((x, y, z) -> x >= 24 && x < 26 && y >= GROUND && y < GROUND + 9 ? Floors.FALLS : 9);
        for (final Body b : List.of(TALL, LOW, WIDE)) {
            for (final double from : new double[] {8.5, 24.5}) {
                final Search.Ask through = new Search.Ask(from, GROUND, 24.5, 40.5, GROUND, 24.5);
                assertEquals(List.of("walk"), ways(find(curtain, b, through)), b.name + " from " + from);
                assertEquals(0, goes(curtain, b, through).bumps, b.name);
            }
            final Lands.Drawn into = lake(6, 0, (x, y, z) -> x >= 22 && x < 25 && y >= GROUND && y < GROUND + 9 ? Floors.FALLS : 9);
            final Route r = find(into, b, over());
            assertTrue(r.legs().stream().allMatch(l -> l.y1() <= GROUND), () -> b.name + ": " + r.legs());
            goes(into, b, over());
            final Route up = find(into, b, new Search.Ask(23.5, GROUND - 5, 24.5, 40.5, GROUND, 24.5));
            assertTrue(up.found() && up.legs().stream().allMatch(l -> l.y1() <= GROUND), () -> b.name + " from under it: " + up.legs());
            assertTrue(find(curtain, b, new Search.Ask(8.5, GROUND, 24.5, 24.5, GROUND, 24.5)).found(), b.name + " to somebody who stands in it");
            for (final int source : new int[] {Floors.WATER, Floors.STREAM}) { // where it comes over an edge it does not fall yet
                final Lands.Drawn whole = lake(6, 0, (x, y, z) -> x < 22 || x >= 25 || y < GROUND || y > GROUND + 9 ? 9 : y == GROUND + 9 ? source : Floors.FALLS);
                final Route at = find(whole, b, over());
                assertTrue(at.found() && ways(at).contains("swim") && !ways(at).contains("under"), () -> b.name + " where a whole fall comes down: " + at.legs());
            }
        }
        assertFalse(find(curtain, Body.walker("dry", 0.6).pace("run", 0.2, 1.8).done(), over()).found(), "to one that does not swim it is deep water");
    }

    @Test
    void itFallsInAndSwimsOn() {
        final Trip t = goes(SearchTest.flat((x, y, z) -> x < 14 && y < GROUND + 2 ? Floors.SOLID : x < 34 && y < GROUND && y > 12 ? Floors.WATER : 9), TALL, new Search.Ask(8.5, GROUND + 2, 24.5, 40.5, GROUND, 24.5));
        assertEquals(GROUND, t.y);
        assertEquals(0, t.longest);
    }

    @Test
    void aRoofOverTheWaterMustLeaveItRoom() {
        // it floats at 1.25 under the surface and is 1.8 high: 0.55 of it is over that
        final Lands.Drawn low = lake(6, 1, (x, y, z) -> x >= 20 && x < 26 && y == GROUND ? Floors.SOLID : 9);
        assertEquals(0, goes(low, TALL, over()).longest);
        final Lands.Drawn shut = lake(6, 0, (x, y, z) -> x >= 20 && x < 26 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        assertFalse(find(shut, under(0), over()).found(), "with no block over the surface it would have to dive");
    }

    // ---- under it ----

    /** From deep under a roof to the far bank. */
    private static final Search.Ask BELOW = new Search.Ask(23.5, GROUND - 5, 24.5, 40.5, GROUND, 24.5);

    /** A roof on the water, from x 20 on, so wide, that goes down a block into it. */
    private static Lands.Drawn roofed(final int wide) {
        return lake(6, 0, (x, y, z) -> x >= 20 && x < 20 + wide && y >= GROUND - 1 && y < GROUND + 4 ? Floors.SOLID : 9);
    }

    @Test
    void itDivesUnderARoofAndComesUpBehindIt() {
        for (final Body b : List.of(TALL, LOW, WIDE)) {
            final Route r = find(roofed(4), b, over());
            assertTrue(ways(r).containsAll(List.of("swim", "under")), b.name + ": " + r.why() + " " + r.legs());
            final Trip t = goes(roofed(4), b, over());
            assertEquals(GROUND, t.y, b.name);
            assertTrue(t.longest > 20 && t.longest < 150, b.name + " was under water for " + t.longest);
        }
        assertFalse(find(roofed(4), under(0), over()).found(), "it never goes under");
    }

    @Test
    void itGoesUnderForNoLongerThanItHasBreath() {
        assertTrue(find(roofed(10), under(200), over()).found());
        assertFalse(find(roofed(10), under(80), over()).found(), "it took 10 blocks at a tenth of a block a tick in 80");
        // with a hole in the roof to breathe at it goes on
        final Lands.Drawn hole = (x, y, z) -> x == 25 && z > 20 && z < 28 && y >= GROUND - 1 ? y < GROUND ? Floors.WATER : Lands.AIR : roofed(11).at(x, y, z);
        final Body b = under(130);
        assertFalse(find(roofed(11), b, over()).found());
        assertTrue(goes(hole, b, over()).longest <= 130);
        // the same for one that floats a whole number of blocks deep: where it floats is a place of its own to it all the same
        final Body whole = body("whole", 0.6, 1.8, 1, 0, 1, 130, 1);
        assertTrue(goes(hole, whole, over()).longest <= 130);
    }

    /** Out of breath under a roof it goes to the nearest air wherever its goal is, if what it has left lasts that long: to the edge, or to where air is caught under the roof. */
    @Test
    void underARoofItFindsTheNearestAir() {
        for (final Body b : List.of(TALL, LOW, WIDE)) {
            final Route r = find(roofed(12), b, BELOW.forAir(100));
            assertTrue(r.found(), b.name + ": " + r.why());
            final Leg last = r.legs().get(r.legs().size() - 1);
            assertTrue(last.x1() < 20 && last.y1() > GROUND - 2, () -> b.name + " ends at " + last);
            assertTrue(goes(roofed(12), b, BELOW.forAir(100)).longest < 100, b.name);
        }
        assertFalse(find(roofed(12), TALL, BELOW.forAir(15)).found(), "it took four blocks at a tenth of a block a tick in 15");
        final Lands.Drawn caught = (x, y, z) -> x >= 24 && x < 28 && z >= 22 && z < 28 && y >= GROUND - 1 && y < GROUND + 2 ? y < GROUND ? Floors.WATER : Lands.AIR : roofed(12).at(x, y, z);
        final Search.Ask near = new Search.Ask(29.5, GROUND - 5, 24.5, 8.5, GROUND, 24.5).forAir(100);
        final Trip t = goes(caught, TALL, near);
        assertTrue(t.x < 28 && t.y > GROUND - 2, "it is at " + t.x + " " + t.y);
    }

    /** From under water it looks for no way that takes longer than the air it has left, and for none straight down to somebody either. */
    @Test
    void withHalfItsAirGoneItGoesHalfAsFar() {
        final Body b = under(100);
        assertTrue(find(roofed(12), b, BELOW).found());
        assertTrue(find(roofed(12), b, BELOW.with(100)).found());
        assertFalse(find(roofed(12), b, BELOW.with(60)).found());
        final Search.Ask along = new Search.Ask(23.5, GROUND - 5, 24.5, 29.5, GROUND - 5, 24.5);
        assertTrue(find(roofed(12), b, along.with(80)).found());
        assertFalse(find(roofed(12), b, along.with(30)).found());
    }

    /** On its way it knows when that has it up again; and out of air it goes for that, and for nothing else. */
    @Test
    void itKnowsWhetherItsWayHasItUpInTime() {
        final JourneyTest.Walk w = new JourneyTest.Walk(roofed(4), TALL, 8.5, GROUND, 24.5, new Journey.Goal(40.5, GROUND, 24.5, 1, "run"), 100);
        assertEquals(Double.MAX_VALUE, w.journey.surfaces());
        for (int i = 0; i < 400 && w.trip.dived < 10; i++) w.tick();
        final double left = w.journey.surfaces();
        final int ticks = w.trip.dived;
        for (int was = -1; was < w.trip.dived; ) { // its eyes are under water for as long as that count goes up
            was = w.trip.dived;
            w.tick();
        }
        final int took = w.trip.dived - ticks;
        assertTrue(took > 15 && Math.abs(took - left) < 0.3 * left, "it said " + left + " ticks, and was up after " + took);
        final JourneyTest.Walk down = new JourneyTest.Walk(lake(6, 0, NO_MORE), TALL, 15.5, GROUND - 1.25, 24.5, new Journey.Goal(20.5, GROUND - 6, 24.5, 1, "run"), 100);
        for (int i = 0; i < 100 && down.trip.dived < 3; i++) down.tick();
        assertEquals(Double.MAX_VALUE, down.journey.surfaces(), "down there it ends");
        final JourneyTest.Walk up = new JourneyTest.Walk(roofed(12), TALL, 23.5, GROUND - 5, 24.5, Journey.Goal.air(23.5, GROUND - 5, 24.5, 100), 100);
        assertEquals(Journey.Now.ARRIVED, up.until(Journey.Now.ARRIVED, 120), up::at);
        assertTrue(up.trip.x < 20 && up.trip.y > GROUND - 1.5, up::at);
        up.ran(4);
    }

    @Test
    void itComesToWhoeverIsDownThere() {
        for (final Body b : List.of(TALL, LOW, WIDE)) {
            for (final double near : new double[] {0, 2}) {
                final Search.Ask down = new Search.Ask(8.5, GROUND, 24.5, 24.5, GROUND - 6, 24.5, near, null, null, 20000);
                final Trip t = goes(lake(6, 0, NO_MORE), b, down);
                assertTrue(Math.abs(t.y - (GROUND - 6)) < 1.5 && Math.hypot(t.x - 24.5, t.z - 24.5) < near + 1, b.name + " is at " + t.x + " " + t.y + " " + t.z);
            }
        }
        // round a wall down there, and into a cave at its end
        final Lands.Drawn cave = lake(8, 0, (x, y, z) -> x >= 28 && x < 34 && y < GROUND ? z >= 23 && z <= 26 && y < GROUND - 5 && y >= GROUND - 8 ? Floors.WATER : Floors.SOLID : x == 22 && z > 8 && y < GROUND ? Floors.SOLID : 9);
        final Search.Ask into = new Search.Ask(8.5, GROUND, 24.5, 31.5, GROUND - 8, 24.5, 0.5, null, null, 20000);
        final Trip t = goes(cave, TALL, into);
        assertTrue(t.y < GROUND - 6 && t.x > 30, "it is at " + t.x + " " + t.y);
        // and back out of it
        assertEquals(GROUND, goes(cave, TALL, new Search.Ask(31.5, GROUND - 8, 24.5, 8.5, GROUND, 24.5)).y);
    }

    /** Straight down to somebody far off it would be under water for 160 ticks and more: it swims over them first. */
    @Test
    void ofTheWaysDownItTakesOneThatItHasBreathFor() {
        final Search.Ask far = new Search.Ask(15.5, GROUND - 1.25, 24.5, 31.5, GROUND - 6, 24.5);
        assertEquals(List.of("under"), ways(find(lake(6, 0, NO_MORE), under(300), far)));
        final Trip t = goes(lake(6, 0, NO_MORE), under(80), far);
        assertTrue(t.longest <= 80, "it was under water for " + t.longest);
    }

    /** Under a roof stands a curtain of air, with water over it: it goes over that, and not through. */
    @Test
    void itKeepsOutOfAirUnderWater() {
        final Lands.Drawn curtain = lake(8, 0, (x, y, z) -> x == 24 && y < GROUND - 4 && y >= GROUND - 8 ? Lands.AIR : roofed(8).at(x, y, z) == Floors.SOLID && y >= GROUND - 1 ? Floors.SOLID : 9);
        final Search.Ask along = new Search.Ask(17.5, GROUND - 8, 24.5, 31.5, GROUND - 8, 24.5);
        final Trip t = goes(curtain, TALL, along);
        assertTrue(t.y < GROUND - 6 && t.x > 30, "it is at " + t.x + " " + t.y);
        assertTrue(find(curtain, TALL, along).legs().stream().anyMatch(l -> l.y1() >= GROUND - 4.5), () -> find(curtain, TALL, along).legs().toString());
    }

    @Test
    void whoStandsUnderNoMoreThanItFloatsIsReachedFromTheSurface() {
        final Route r = find(lake(6, 0, NO_MORE), TALL, new Search.Ask(8.5, GROUND, 24.5, 24.5, GROUND - 2, 24.5));
        assertTrue(r.found() && !ways(r).contains("under"), r.why() + " " + r.legs());
    }

    @Test
    void pushedIntoDeepWaterItComesUpAndOut() {
        for (final Body b : List.of(TALL, LOW, WIDE, under(0))) {
            for (final int deep : new int[] {3, 6}) {
                final Search.Ask out = new Search.Ask(20.3, GROUND - deep, 24.1, 40.5, GROUND, 24.5);
                assertEquals(GROUND, goes(lake(6, 0, NO_MORE), b, out).y, b.name + " from " + deep);
            }
        }
    }

    @Test
    void itBeginsUnderARoofAndHasToFindTheWayOut() {
        final Search.Ask out = new Search.Ask(23.5, GROUND - 5, 24.5, 40.5, GROUND, 24.5);
        final Trip t = goes(roofed(8), TALL, out);
        assertEquals(GROUND, t.y);
        assertEquals(Route.Why.ADRIFT, find(roofed(8), under(0), out).why());
    }

    @Test
    void noPartOfABlockMayBeInItsWay() {
        // posts across the lake with a gap of a block: only the slim one goes through
        final Lands.Drawn posts = lake(6, 0, (x, y, z) -> x == 24 && z % 2 == 0 && y < GROUND + 3 ? Lands.POST : 9);
        goes(posts, TALL, over());
        assertFalse(find(posts, WIDE, over()).found());
        // a wall down to two blocks over the bed: it goes beneath, and no more once half a block lies there
        for (final int bed : new int[] {9, Lands.SLAB}) {
            final Lands.Drawn gate = lake(4, 0, (x, y, z) -> x != 24 ? 9 : y >= GROUND - 2 && y < GROUND + 4 ? Floors.SOLID : y == GROUND - 4 ? bed : 9);
            assertEquals(bed == 9, find(gate, TALL, over()).found());
            if (bed == 9) goes(gate, TALL, over());
        }
    }

    /** Lakes among hills, with rock on them and in them: whoever finds a way comes there by it, out of breath nowhere, and to somebody under water too. */
    @Test
    void itComesAcrossEveryDrawnLake() {
        int swam = 0;
        int dived = 0;
        int found = 0;
        final StringBuilder lost = new StringBuilder();
        for (int seed = 1; seed <= 40; seed++) {
            final Lands.Drawn land = Lands.lakes(seed);
            final Floors map = Lands.floors(land, Lands.WIDE, 112, Lands.WIDE);
            for (final Body b : List.of(TALL, LOW, WIDE)) {
                for (final boolean down : new boolean[] {false, true}) {
                    final double[] from = WayTrial.ground(land, b, 10 + seed * 7 % 20, 12 + seed * 37 % 70, false);
                    final double[] to = WayTrial.ground(land, b, 82 - seed * 5 % 20, 12 + seed * 53 % 70, down);
                    if (from == null || to == null) continue;
                    final Search.Ask ask = new Search.Ask(from[0], from[1], from[2], to[0], to[1], to[2], 1, null, null, 20000).as(b);
                    final Search s = new Search(map, b, ask);
                    s.work(Integer.MAX_VALUE);
                    final Route r = s.route();
                    if (!r.found()) continue;
                    found++;
                    if (ways(r).contains("swim")) swam++;
                    if (ways(r).contains("under")) dived++;
                    final Trip t = new Trip(land, b, from[0], from[1], from[2], 0);
                    final Follower.Now now = t.follow(map, ask, r);
                    final String said = b.name + " on " + seed + (down ? " down" : "") + ": " + now + " " + t.why + " at " + t.x + " " + t.y + " " + t.z + ", inside " + t.inside + ", dry " + t.dry + ", longest " + t.longest;
                    if (now != Follower.Now.THERE || t.inside + t.dry > 0 || t.longest > 165) lost.append(said).append('\n');
                }
            }
        }
        assertEquals("", lost.toString(), found + " found, " + swam + " swam, " + dived + " dived");
        assertTrue(found > 120 && swam > 80 && dived > 40, found + " found, " + swam + " swam, " + dived + " dived");
    }

    /** With looks as slow as on a busy server it comes there too, by what it knows before the look is done; and after a goal that moves, over and under water. */
    @Test
    void itSetsOutBeforeItsLookIsDoneAndGoesAfterWhoeverMoves() {
        for (final int places : new int[] {5, 10, 100}) {
            for (final Body b : List.of(TALL, LOW, WIDE)) {
                final JourneyTest.Walk over = new JourneyTest.Walk(lake(6, 0, NO_MORE), b, 8.5, GROUND, 24.5, new Journey.Goal(40.5, GROUND, 24.5, 1, "run"), places);
                assertEquals(Journey.Now.ARRIVED, over.until(Journey.Now.ARRIVED, 900), () -> b.name + " at " + places + ": " + over.at());
                over.ran(8);
                assertEquals(0, over.trip.dry, b.name);
                final JourneyTest.Walk in = new JourneyTest.Walk(lake(6, 0, NO_MORE), b, 20.5, GROUND - 6, 24.5, new Journey.Goal(40.5, GROUND, 24.5, 1, "run"), places);
                assertEquals(Journey.Now.ARRIVED, in.until(Journey.Now.ARRIVED, 900), () -> b.name + " pushed in, at " + places + ": " + in.at());
                in.ran(8);
                assertTrue(in.trip.longest < 120, b.name + " was under water for " + in.trip.longest);
            }
        }
        for (final int deep : new int[] {0, 1, 5}) { // they swim on before it
            final double y = deep == 0 ? GROUND - 1.25 : GROUND - deep;
            final JourneyTest.Walk w = new JourneyTest.Walk(lake(6, 0, NO_MORE), TALL, 15.5, GROUND - 1.25, 24.5, new Journey.Goal(19.5, y, 24.5, 1, "run"), 10);
            for (int i = 0; i < 150; i++) {
                w.goal = new Journey.Goal(19.5 + Math.min(12, i * 0.08), y, 24.5 + 6 * Math.sin(i / 40.0), 1, "run");
                w.tick();
            }
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 150), () -> deep + " deep: " + w.at());
            w.ran(8);
            assertEquals(0, w.trip.dry);
            assertTrue(Math.abs(w.trip.y - y) < 1.5, deep + " deep: " + w.at());
        }
    }

    @Test
    void noneSwimsAndGoesAlongTheBottom() {
        assertThrows(IllegalArgumentException.class, () -> Body.walker("both", 1).pace("walk", 0.1, 1).dives(2).swim(new Body.Swim(0.5, 0.5, 0.1, 0.1, 100, 1)).done());
        assertThrows(IllegalArgumentException.class, () -> new Body.Swim(0, 0.5, 0.1, 0.1, 100, 1));
    }
}
