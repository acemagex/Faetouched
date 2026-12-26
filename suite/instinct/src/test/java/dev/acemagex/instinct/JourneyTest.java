package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.tool.Trip;
import dev.acemagex.instinct.tool.WayTrial;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Line;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** From the first look to the end of the way, with looks that take as many ticks as a test wants. {@link Trip} moves the body over the drawn blocks. */
class JourneyTest {
    private static final int GROUND = 20;
    private static final Body MAN = Bodies.humanoid();
    private static final int AT_ONCE = Integer.MAX_VALUE;

    private static Lands.Drawn flat(final Lands.Drawn more) {
        return SearchTest.flat(more);
    }

    private static final Lands.Drawn OPEN = flat((x, y, z) -> 9);

    /** A look that goes on by so many places in each tick, after the body's own turn, as the server's does. */
    private static final class Slow implements Journey.Look {
        final Floors map;
        final Search search;
        Search.Now now = Search.Now.LOOKS;
        boolean asked;
        boolean stopped;
        Route soFar;

        Slow(final Floors map, final Body body, final Search.Ask ask) {
            this.map = map;
            search = new Search(map, body, ask);
        }

        void goes(final int places) {
            if (asked && soFar == null) soFar = search.route();
            else if (now != Search.Now.DONE) now = search.work(places);
        }

        @Override
        public Floors land() {
            return map;
        }

        @Override
        public void give(final int... cube) {
            throw new AssertionError("this map lacks no cube");
        }

        @Override
        public void renew() {
        }

        @Override
        public boolean done() {
            return now == Search.Now.DONE;
        }

        @Override
        public Route route() {
            return search.route();
        }

        @Override
        public Route soFar() {
            asked = true;
            return soFar;
        }

        @Override
        public void stop() {
            stopped = true;
        }
    }

    /** A body on its way over drawn land. */
    private static final class Walk {
        final Body body;
        final Trip trip;
        final Journey journey;
        final List<Slow> looks = new ArrayList<>();
        final int places;
        Floors map;
        Journey.Goal goal;
        double able = 9;
        int ticks;
        int guessed;
        /** The least of its height while it was on a guess, and the farthest it came along x then. */
        double lowest = 99;
        double farthest;

        Walk(final Lands.Drawn land, final Body body, final double x, final double y, final double z, final Journey.Goal goal, final int places) {
            this.body = body;
            this.goal = goal;
            this.places = places;
            map = SearchTest.map(land);
            trip = new Trip(land, body, x, y, z, -90);
            journey = new Journey(body, ask -> {
                looks.add(new Slow(map, body, ask));
                return looks.get(looks.size() - 1);
            });
        }

        void tick() {
            ticks++;
            final double was = trip.yaw;
            journey.tick(trip.x, trip.y, trip.z, trip.yaw, able, trip.stands(), goal);
            assertTrue(Math.abs(Math.IEEEremainder(journey.yaw() - was, 360)) <= body.turn + 1e-9, "it turned " + (journey.yaw() - was));
            assertTrue(journey.pace() <= able + 1e-9, "it can go " + able + " and was told " + journey.pace());
            trip.tick(journey.yaw(), journey.course(), journey.pace(), body.paces.get(0).high());
            if (journey.guesses()) {
                guessed++;
                lowest = Math.min(lowest, trip.y);
                farthest = Math.max(farthest, trip.x);
            }
            if (!looks.isEmpty() && !looks.get(looks.size() - 1).stopped) looks.get(looks.size() - 1).goes(places);
        }

        /** On until that is how it stands, or so many ticks are over. */
        Journey.Now until(final Journey.Now what, final int most) {
            for (int i = 0; i < most && journey.now() != what; i++) tick();
            return journey.now();
        }

        void ran() {
            ran(0);
        }

        /** @param touches ticks in which it may have touched a corner: the game moves a body along x and then along z, so one that goes straight past a corner by a hair may touch it */
        void ran(final int touches) {
            assertTrue(trip.bumps <= touches, "it ran into something " + trip.bumps + " times");
            assertEquals(0, trip.inside, "it was in something");
            assertEquals(0, trip.harmed, "it came to harm");
        }

        String at() {
            return trip.x + " " + trip.y + " " + trip.z + " after " + ticks + " ticks, " + journey.now() + ", " + looks.size() + " looks";
        }
    }

    private static Journey.Goal goal(final double x, final double z, final double within) {
        return new Journey.Goal(x, GROUND, z, within, "run");
    }

    @Test
    void aShortLookIsWaitedFor() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        w.tick();
        w.tick();
        assertTrue(w.journey.pace() > 0, "it goes in the second tick");
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400));
        assertEquals(1, w.looks.size());
        assertEquals(0, w.guessed);
        assertEquals(30 / 0.2, w.ticks, 5);
        w.ran();
        for (int i = 0; i < 50; i++) w.tick();
        assertEquals(Journey.Now.ARRIVED, w.journey.now());
        assertEquals(1, w.looks.size(), "there, it looks for nothing");
    }

    /** Three walls about the straight way, open to the west: whoever goes straight for the goal comes to stand in it. */
    private static final Lands.Drawn POCKET = flat((x, y, z) -> y >= GROUND && y < GROUND + 4 && (x == 24 && z >= 14 && z <= 34 || x >= 10 && x <= 24 && (z == 14 || z == 34)) ? Floors.SOLID : 9);

    @Test
    void itSetsOutOnTheBestWaySoFarAndTurnsBackWhereThatWasWrong() {
        final Walk w = new Walk(POCKET, MAN, 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), 8);
        assertEquals(Journey.Now.LOOKING, w.journey.now());
        assertEquals(Journey.Now.UNDER_WAY, w.until(Journey.Now.UNDER_WAY, 8), "it still stands and waits");
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
        assertTrue(w.farthest > 18, "it came no farther into the pocket than " + w.farthest);
        assertEquals(1, w.looks.size(), "the answer to its one look is enough to turn back by");
        w.ran();
        final Walk knows = new Walk(POCKET, MAN, 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        assertEquals(Journey.Now.ARRIVED, knows.until(Journey.Now.ARRIVED, 900));
        assertTrue(w.trip.gone < knows.trip.gone + 26, "it went " + w.trip.gone + " blocks where " + knows.trip.gone + " lead there");
    }

    @Test
    void itTurnsBackRoundTheCornersItCameBy() {
        // the pocket again, and within it a wall with a gap at either end by turns: the way back is no straight line
        final Lands.Drawn winding = flat((x, y, z) -> y >= GROUND && y < GROUND + 4 && (x == 24 && z >= 14 && z <= 34 || x >= 10 && x <= 24 && (z == 14 || z == 34) || x == 16 && z > 14 && z < 28 || x == 20 && z > 22 && z < 34) ? Floors.SOLID : 9);
        double farthest = 0;
        for (int places = 5; places < 150; places = places * 5 / 4 + 1) { // the slower the look, the nearer its first way ends and the longer it goes it
            final Walk w = new Walk(winding, MAN, 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), places);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 1200), w.at());
            farthest = Math.max(farthest, w.farthest);
            assertEquals(1, w.looks.size(), "with " + places + " places a tick");
            w.ran(1);
        }
        assertTrue(farthest > 17, "it never came past the first wall: " + farthest);
    }

    /** A pit three deep across the straight way, which nobody comes out of again; a bridge lies far aside. */
    private static final Lands.Drawn PIT = flat((x, y, z) -> x >= 16 && x < 32 && z < 40 && y >= GROUND - 3 && y < GROUND ? Lands.AIR : 9);

    @Test
    void onAGuessItTakesNoStepItCannotTakeBack() {
        final Walk w = new Walk(PIT, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), 8);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
        assertTrue(w.guessed > 20, "it was on a guess for " + w.guessed + " ticks only, so this shows nothing");
        assertEquals(GROUND, w.lowest, 1e-9, "it went down into the pit");
        w.ran();
    }

    /** The goal stands within walls that nobody comes through. */
    private static final Lands.Drawn SHUT = flat((x, y, z) -> x >= 36 && x < 45 && z >= 20 && z < 29 && !(x > 36 && x < 44 && z > 20 && z < 28) && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);

    @Test
    void whereNoWayLeadsItGoesAsNearAsItCanAndLooksSeldom() {
        final Walk w = new Walk(SHUT, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), 40);
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 900), w.at());
        assertEquals(35.7, w.trip.x, 0.5, "it stands before the wall");
        final double x = w.trip.x;
        final double z = w.trip.z;
        final int before = w.looks.size();
        for (int i = 0; i < 600; i++) {
            w.tick();
            assertEquals(Journey.Now.NO_WAY, w.journey.now(), "tick " + i);
            assertTrue(Math.hypot(w.trip.x - x, w.trip.z - z) < 0.05, "it went off again, to " + w.trip.x + " " + w.trip.z);
        }
        assertTrue(w.looks.size() - before >= 4 && w.looks.size() - before <= 6, "it looked " + (w.looks.size() - before) + " times in 600 ticks");
        w.map = SearchTest.map(OPEN);
        final Walk on = new Walk(OPEN, MAN, w.trip.x, GROUND, w.trip.z, w.goal, 40);
        assertEquals(Journey.Now.ARRIVED, on.until(Journey.Now.ARRIVED, 200));
        assertEquals(Journey.Now.UNDER_WAY, w.until(Journey.Now.UNDER_WAY, 260), "once the walls are gone it finds that out");
    }

    @Test
    void aGoalElsewhereEndsTheWait() {
        final Walk w = new Walk(SHUT, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        w.until(Journey.Now.NO_WAY, 900);
        for (int i = 0; i < 300; i++) w.tick();
        assertEquals(Journey.Now.NO_WAY, w.journey.now());
        w.goal = goal(20.5, 10.5, 2);
        assertEquals(Journey.Now.UNDER_WAY, w.until(Journey.Now.UNDER_WAY, 25));
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300));
    }

    @Test
    void rightUnderItsGoalItIsThere() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, new Journey.Goal(30.5, GROUND + 6, 24.5, 2, "run"), AT_ONCE);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
        assertEquals(30.5, w.trip.x, 2.1);
        final int looks = w.looks.size();
        for (int i = 0; i < 100; i++) w.tick();
        assertEquals(looks, w.looks.size());
    }

    @Test
    void itRunsDownOneWhoFlees() {
        final Walk w = new Walk(OPEN, MAN, 4.5, GROUND, 24.5, goal(10.5, 24.5, 2), 60);
        int stood = 0;
        for (int i = 0; i < 260 && w.journey.now() != Journey.Now.ARRIVED; i++) {
            w.goal = goal(Math.min(44.5, 10.5 + 0.13 * i), 24.5 + 4 * Math.sin(i / 50.0), 2);
            w.tick();
            if (i > 5 && w.journey.now() != Journey.Now.ARRIVED && w.journey.pace() == 0) stood++;
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        assertTrue(stood <= 2, "it stood for " + stood + " ticks on the way");
        assertTrue(w.looks.size() < w.ticks / 5, w.looks.size() + " looks in " + w.ticks + " ticks");
        w.ran();
    }

    @Test
    void itGoesOnAsItWentWhileItLooksAnew() {
        final Walk w = new Walk(POCKET, MAN, 30.5, GROUND, 24.5, goal(46.5, 8.5, 1), AT_ONCE);
        w.until(Journey.Now.UNDER_WAY, 5);
        final Walk slow = new Walk(OPEN, MAN, 4.5, GROUND, 8.5, goal(44.5, 8.5, 1), 12);
        slow.until(Journey.Now.UNDER_WAY, 60);
        while (slow.journey.guesses()) slow.tick();
        slow.goal = goal(44.5, 20.5, 1);
        int stood = 0;
        while (slow.journey.now() == Journey.Now.UNDER_WAY && slow.ticks < 900) {
            slow.tick();
            if (slow.journey.pace() == 0) stood++;
        }
        assertEquals(Journey.Now.ARRIVED, slow.journey.now(), slow.at());
        assertTrue(stood <= 2, "it stood for " + stood + " ticks");
        assertEquals(2, slow.looks.size());
        slow.ran();
    }

    @Test
    void pushedAsideItFindsItsWayAgain() {
        final Walk w = new Walk(POCKET, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        for (int i = 0; i < 40; i++) w.tick();
        w.trip.x += 2; // from where it sees its way still
        for (int i = 0; i < 40; i++) w.tick();
        assertEquals(1, w.looks.size());
        w.trip.x = 20.5; // and into the pocket, from where it does not
        w.trip.z = 24.5;
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
        assertEquals(2, w.looks.size());
    }

    @Test
    void offALedgeWhileItLooksItLooksOnceMoreFromBelow() {
        // its first way leads down a ledge; as it goes there its goal moves, and the answer comes for one who still stands above
        final Lands.Drawn ledge = flat((x, y, z) -> x < 20 && y >= GROUND && y < GROUND + 2 ? Floors.SOLID : 9);
        final Walk w = new Walk(ledge, MAN, 16.5, GROUND + 2, 24.5, goal(40.5, 24.5, 1), AT_ONCE);
        for (int i = 0; i < 6; i++) w.tick();
        assertEquals(Journey.Now.UNDER_WAY, w.journey.now());
        final Walk slow = new Walk(ledge, MAN, 8.5, GROUND + 2, 24.5, goal(40.5, 24.5, 1), 30);
        slow.until(Journey.Now.UNDER_WAY, 60);
        while (slow.trip.x < 17) slow.tick();
        slow.goal = goal(40.5, 40.5, 1);
        assertEquals(Journey.Now.ARRIVED, slow.until(Journey.Now.ARRIVED, 900), slow.at());
        assertEquals(GROUND, slow.trip.y, 1e-9);
        slow.ran();
    }

    @Test
    void whatSlowsItDoesNotMakeItStuck() {
        final Walk w = new Walk(POCKET, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        w.able = 0.03;
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 4000), w.at());
        assertEquals(1, w.looks.size());
        w.ran();
    }

    @Test
    void heldFastItSaysThatItCannotGetThere() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        for (int i = 0; i < 400 && w.journey.now() != Journey.Now.NO_WAY; i++) {
            w.tick();
            w.trip.x = 8.5;
            w.trip.z = 24.5;
        }
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
        assertTrue(w.looks.size() <= 4, w.looks.size() + " looks");
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), "let go, it goes: " + w.at());
    }

    @Test
    void itSaysWhatLiesAhead() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).steep(new Line.Steep(3, 6, 1.5, 6), 0.2).done();
        final Lands.Drawn stairs = flat((x, y, z) -> y >= GROUND && y < GROUND + Math.min(5, x - 24) ? Floors.SOLID : 9);
        final Walk w = new Walk(stairs, climber, 4.5, GROUND, 24.5, new Journey.Goal(44.5, GROUND + 5, 24.5, 1, "run"), AT_ONCE);
        double steep = 0;
        double open = 0;
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 400) {
            w.tick();
            final Follower.Ahead a = w.journey.ahead(6);
            assertFalse(a == Follower.Ahead.ROUND, "nothing to go round at " + w.at());
            if (a == Follower.Ahead.STEEP && steep == 0) steep = w.trip.x;
            if (a == Follower.Ahead.OPEN && steep > 0 && open == 0) open = w.trip.x;
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now());
        assertEquals(27 - 6 - 6, steep, 0.5, "six blocks before the six in which it goes up three: that is at 27");
        assertEquals(28.5, open, 1.5, "with less than a block and a half of them left");
        final Walk round = new Walk(POCKET, MAN, 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        round.tick();
        round.tick();
        assertEquals(Follower.Ahead.ROUND, round.journey.ahead(12));
    }

    /** Over made-up hills and caverns, with looks so long that it nearly always sets out on a guess: it comes to where a look that is waited for says one can. */
    @Test
    void overWildLandItAlwaysComesThere() {
        int guessed = 0;
        int there = 0;
        for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : Lands.deep().entrySet()) {
            for (int seed = 1; seed <= 6; seed++) {
                final Lands.Drawn land = kind.getValue().apply(seed);
                final Floors map = Lands.floors(land, Lands.WIDE, 128, Lands.WIDE);
                for (final Body body : List.of(MAN, Body.walker("wide", 1.9).pace("run", 0.35, 2.4).turn(6).drop(1).done())) {
                    final Search.Ask ask = WayTrial.between(land, map, body, seed);
                    if (ask == null) continue;
                    final Search s = new Search(map, body, ask);
                    s.work(Integer.MAX_VALUE);
                    final Walk w = new Walk(OPEN, body, 8, GROUND, 8, new Journey.Goal(ask.x1(), ask.y1(), ask.z1(), 1, "run"), 12);
                    w.map = map;
                    final String what = kind.getKey() + " " + seed + " " + body.name;
                    final Trip trip = new Trip(land, body, ask.x0(), ask.y0(), ask.z0(), 0);
                    final Journey.Goal goal = w.goal;
                    int ticks = 0;
                    for (; ticks < 6000 && w.journey.now() != Journey.Now.ARRIVED && w.journey.now() != Journey.Now.NO_WAY; ticks++) {
                        w.journey.tick(trip.x, trip.y, trip.z, trip.yaw, 9, trip.stands(), goal);
                        trip.tick(w.journey.yaw(), w.journey.course(), w.journey.pace(), body.paces.get(0).high());
                        if (!w.looks.isEmpty() && !w.looks.get(w.looks.size() - 1).stopped) w.looks.get(w.looks.size() - 1).goes(w.places);
                        if (w.journey.guesses()) w.guessed++;
                    }
                    if (w.guessed > 0) guessed++;
                    if (s.route().found()) {
                        there++;
                        assertEquals(Journey.Now.ARRIVED, w.journey.now(), what + ": a way leads there, and it stands at " + trip.x + " " + trip.y + " " + trip.z + " after " + ticks + " ticks and " + w.looks.size() + " looks, on its way to " + ask);
                    }
                    assertEquals(0, trip.inside, what + ": inside something");
                    assertEquals(0, trip.harmed, what + ": harmed");
                }
            }
        }
        assertTrue(there >= 10 && guessed >= 10, there + " came there and " + guessed + " set out on a guess: too few to show anything");
    }
}
