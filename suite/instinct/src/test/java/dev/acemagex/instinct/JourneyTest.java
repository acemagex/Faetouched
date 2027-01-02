package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.tool.Trip;
import dev.acemagex.instinct.tool.WayTrial;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Journey;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Line;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Surface;
import dev.acemagex.instinct.way.Ways;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.Supplier;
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

    /** A look that goes on by so many places in each tick, after the body's own turn, as the server's does. Its map is empty at first, as the server's is, and gets each cube that it asks for. */
    private static final class Slow implements Journey.Look {
        final Supplier<Floors> real;
        final Floors map;
        final Search search;
        final Search.Ask ask;
        Search.Now now = Search.Now.LOOKS;
        boolean asked;
        boolean stopped;
        Route soFar;

        Slow(final Supplier<Floors> real, final Body body, final Search.Ask ask) {
            this.real = real;
            final Floors r = real.get();
            map = new Floors(r.x0, r.y0, r.z0, r.wide, r.high, r.deep);
            search = new Search(map, body, ask);
            this.ask = ask;
        }

        void goes(final int places) {
            if (asked && soFar == null && now != Search.Now.DONE) {
                soFar = search.route();
                return;
            }
            for (int i = 0; i < (places == AT_ONCE ? 1000 : 1) && now != Search.Now.DONE; i++) {
                if (now == Search.Now.WANTS) give(search.wants());
                now = search.work(places);
            }
        }

        @Override
        public Floors land() {
            return map;
        }

        @Override
        public void give(final int... cube) {
            map.set(cube[0], cube[1], cube[2], real.get().get(cube[0], cube[1], cube[2]));
        }

        @Override
        public void renew() {
            for (int y = 0; y < map.high; y++) for (int z = 0; z < map.deep; z++) for (int x = 0; x < map.wide; x++) if (map.get(x, y, z) != null) give(x, y, z);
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
    static final class Walk {
        Body body;
        final Trip trip;
        final Journey journey;
        final List<Slow> looks = new ArrayList<>();
        /** What the body meets, and what the looks are told of it. */
        Lands.Drawn real;
        Floors map;
        int places;
        Journey.Goal goal;
        double able = 9;
        int ticks;
        /** Whether it is in deep water, where the game lets a creature steer. */
        boolean soaked;
        /** How high the bottom lies, which is what the server says of one that swims over that; not a number for where it is. */
        double bottom = Double.NaN;
        /** Whether whoever plays its next move has it stand. */
        boolean held;
        int guessed;
        /** The least of its height while it was on a guess, and the farthest it came along x then. */
        double lowest = 99;
        double farthest;

        Walk(final Lands.Drawn land, final Body body, final double x, final double y, final double z, final Journey.Goal goal, final int places) {
            this.body = body;
            this.goal = goal;
            this.places = places;
            builds(land);
            trip = new Trip((bx, by, bz) -> real.at(bx, by, bz), body, x, y, z, -90);
            journey = new Journey(body, (ask, bx, by, bz) -> {
                looks.add(new Slow(() -> map, this.body, ask));
                return looks.get(looks.size() - 1);
            });
        }

        /** The land is another from now on. */
        void builds(final Lands.Drawn land) {
            real = land;
            map = SearchTest.map(land);
        }

        void tick() {
            ticks++;
            final double was = trip.yaw;
            final boolean swims = !Double.isNaN(bottom) && real.at((int) Math.floor(trip.x), (int) Math.floor(trip.y), (int) Math.floor(trip.z)) == Floors.WATER;
            journey.tick(trip.x, swims ? bottom : trip.y, trip.z, trip.yaw, able, trip.stands() || soaked || body.swim != null && trip.wet(), goal);
            assertTrue(Math.abs(Math.IEEEremainder(journey.yaw() - was, 360)) <= body.turn + 1e-9, "it turned " + (journey.yaw() - was));
            assertTrue(journey.pace() <= able + 1e-9, "it can go " + able + " and was told " + journey.pace());
            if (held) journey.held();
            final double rise = body.swim != null && trip.wet() && (journey.now() != Journey.Now.UNDER_WAY || journey.at() < 0) ? 0 : journey.rise(); // who swims stays as deep as it is while it waits
            trip.tick(journey.yaw(), journey.course(), journey.pace(), body.paces.get(0).high(), journey.jumps(), rise, journey.lifts());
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

    // ---- moves, which somebody else plays ----

    private static Body frog(final double high) {
        return frog(high, 2);
    }

    private static Body frog(final double high, final double run) {
        return Body.walker("frog", 0.6).pace("run", 0.2, high).step(1).drop(1).way(new Ways.Leap(1, 8, 1, 1, run, run, high, (far, up) -> 20)).done();
    }

    private static final Body FROG = frog(1.8);
    /** Four blocks of nothing across the land, but for the first so many of its width. */
    private static Lands.Drawn gap(final int bridge) {
        return flat((x, y, z) -> x >= 24 && x < 28 && z >= bridge && y >= 3 ? Lands.AIR : 9);
    }

    private static Walk frog(final Lands.Drawn land, final double x) {
        return new Walk(land, FROG, x, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
    }

    private static void ready(final Walk w, final int most) {
        for (int i = 0; i < most && !w.journey.ready(); i++) w.tick();
        assertTrue(w.journey.ready(), () -> "it does not stand before its leap, but at " + w.at());
        assertEquals("leap", w.journey.move().way().name);
    }

    @Test
    void itStandsWhereAMoveBeginsUntilThatIsPlayedAndGoesOnByTheSameWay() {
        final Walk w = frog(gap(0), 8.5);
        for (int i = 0; i < 30; i++) w.tick();
        assertEquals("leap", w.journey.move().way().name, "it knows of it as it comes to it");
        final double before = w.journey.toMove();
        w.tick();
        assertEquals(before - 0.2, w.journey.toMove(), 0.02, "and how far that is yet");
        ready(w, 200);
        final Leg leap = w.journey.move();
        assertEquals(2, w.journey.toMove(), 0.25, "with its run-up before it");
        assertEquals(leap.x0(), w.trip.x, 0.25);
        assertEquals(-90, Math.IEEEremainder(w.trip.yaw, 360), 1.01, "it faces the gap");
        final double stood = w.trip.x;
        for (int i = 0; i < 500; i++) w.tick();
        assertTrue(w.journey.ready() && w.trip.x == stood, "it waits there, for as long as that takes");
        w.trip.x = leap.x1() + 1.3; // whoever plays it has a say in where it lands
        w.trip.z += 0.6;
        w.journey.crossed();
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), w::at);
        assertEquals(1, w.looks.size(), "it needed no other way");
        w.ran();
    }

    @Test
    void aMoveMayBeginBeforeItStandsThere() {
        final Walk w = frog(gap(0), 8.5);
        for (int i = 0; i < 200 && w.journey.toMove() > 5; i++) w.tick();
        assertTrue(w.journey.pace() > 0.19 && !w.journey.ready(), "it still runs");
        w.trip.x = w.journey.move().x1();
        w.journey.crossed();
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), w::at);
        assertEquals(1, w.looks.size());
        w.ran();
    }

    @Test
    void withNoRoomBehindItAMoveBeginsAtTheEdge() {
        final Lands.Drawn walled = (x, y, z) -> x < 23 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : gap(0).at(x, y, z);
        final Walk w = frog(walled, 23.5);
        ready(w, 60);
        assertEquals(0, w.journey.toMove(), 0.05);
        final Walk open = frog(gap(0), 23.5);
        ready(open, 120);
        assertEquals(2, open.journey.toMove(), 0.25, "else it goes back for its run-up");
    }

    @Test
    void whereNothingComesOfAMoveItLooksForAWayWithout() {
        final Walk w = frog(gap(2), 8.5); // nearer, and it would take the bridge at once
        ready(w, 200);
        w.journey.refuses(w.trip.x, w.trip.z, w.goal);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 600), w::at);
        assertEquals(2, w.looks.size());
        w.ran(2);
        final Walk none = frog(gap(0), 8.5);
        ready(none, 200);
        none.journey.refuses(none.trip.x, none.trip.z, none.goal);
        assertEquals(Journey.Now.NO_WAY, none.until(Journey.Now.NO_WAY, 60), none::at);
        for (int i = 0; i < 400; i++) none.tick();
        assertFalse(none.journey.ready(), "nor does it try that again for the same place");
        none.goal = goal(40.5, 34.5, 2);
        ready(none, 200);
    }

    @Test
    void whatCameToNothingIsNotTriedAgainWhileItWaitsThere() {
        // the edge, where it waits, lies farther from where the leap begins than what counts as elsewhere
        final Walk w = new Walk(gap(0), frog(1.8, 5), 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        ready(w, 200);
        w.journey.refuses(w.trip.x, w.trip.z, w.goal);
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 100), w::at);
        for (int i = 0; i < 1500; i++) {
            w.tick();
            assertTrue(!w.journey.ready() && w.journey.now() == Journey.Now.NO_WAY, w::at);
        }
    }

    @Test
    void onItsWayRoundItDoesNotTurnBackForTheMoveThatCameToNothing() {
        final Walk w = frog(gap(2), 8.5);
        ready(w, 200);
        w.journey.refuses(w.trip.x, w.trip.z, w.goal);
        w.able = 0.1;
        for (int i = 0; i < 120; i++) w.tick();
        final double z = w.trip.z;
        assertTrue(z < 20 && z > 10, w::at);
        final int looks = w.looks.size();
        final Journey.Goal g = w.goal;
        w.goal = new Journey.Goal(g.x(), g.y(), g.z(), g.within(), g.pace(), null, Set.of("walk", "wade", "drop", "leap")); // the same, and it looks anew
        for (int i = 0; i < 20; i++) w.tick();
        assertEquals(looks + 1, w.looks.size(), w::at);
        w.journey.stop(); // nor after a pause
        for (int i = 0; i < 20; i++) w.tick();
        assertEquals(looks + 2, w.looks.size(), w::at);
        assertTrue(w.trip.z < z - 3, w::at);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 1200), w::at);
    }

    @Test
    void aPauseDoesNotMakeItTryAgainAtOnce() {
        final Walk was = frog(gap(2), 8.5);
        ready(was, 200);
        was.journey.refuses(was.trip.x, was.trip.z, was.goal);
        for (int i = 0; i < 20; i++) was.tick();
        was.journey.stop();
        final Walk w = frog(gap(2), was.trip.x);
        w.journey.remembers(was.journey);
        for (int i = 0; i < 600 && w.journey.now() != Journey.Now.ARRIVED; i++) {
            w.tick();
            assertFalse(w.journey.ready(), w::at);
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w::at);
        final Walk clean = frog(gap(2), was.trip.x);
        ready(clean, 200);
    }

    @Test
    void whileItIsHadToStandItIsNotStuck() {
        final Walk w = frog(gap(0), 8.5);
        for (int i = 0; i < 200 && w.journey.toMove() > 6; i++) w.tick();
        final double x = w.trip.x;
        w.held = true;
        for (int i = 0; i < 400; i++) w.tick();
        assertEquals(x, w.trip.x);
        w.held = false;
        for (int i = 0; i < 100 && !w.journey.ready(); i++) {
            w.tick();
            assertEquals(24.5, w.trip.z, 0.05, "it takes no step aside");
        }
        ready(w, 1);
        assertEquals(1, w.looks.size());
    }

    @Test
    void hadToStandNowAndThenItIsStuckAllTheSame() {
        final Walk w = frog(gap(0), 8.5);
        final Lands.Drawn land = w.real;
        w.real = (x, y, z) -> x == 18 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : land.at(x, y, z); // a wall that no map knows
        for (int i = 0; i < 1500 && w.journey.now() != Journey.Now.NO_WAY; i++) {
            w.held = i % 9 < 4;
            w.tick();
        }
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w::at);
    }

    @Test
    void aLongRunUpIsGoneBackToAsWell() {
        final Walk w = new Walk(gap(0), frog(1.8, 17), 16.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        ready(w, 200);
        assertEquals(17, w.journey.toMove(), 0.2, w::at);
        assertTrue(w.trip.x < 8, w::at);
        // one that comes from behind that stops there, and does not run past it first
        final Walk from = new Walk(gap(0), frog(1.8, 17), 2.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        double most = 0;
        for (int i = 0; i < 200 && !from.journey.ready(); i++) {
            from.tick();
            most = Math.max(most, from.trip.x);
        }
        assertTrue(from.journey.ready() && most < 8, "it came as far as " + most + ", " + from.at());
    }

    @Test
    void itHasMadeAMoveOnceItIsNearerToItsEndThanToTheEdge() {
        // it begins farther before the edge than the leap is long
        final Walk w = new Walk(gap(0), frog(1.8, 8), 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        ready(w, 200);
        final Leg move = w.journey.move();
        final double edge = w.trip.x + w.journey.toMove();
        assertTrue(!w.journey.across(edge - 0.3, GROUND, 24.5) && !w.journey.across(edge + 1, GROUND, 24.5));
        assertTrue(w.journey.across(move.x1(), GROUND, 24.5) && w.journey.across(move.x1() - 1, GROUND, 24.5));
    }

    @Test
    void noLeapIsLongerThanItsBodySays() {
        for (final double far : new double[] {3, 4, 5.5, 8, 12}) {
            final Walk w = new Walk(flat((x, y, z) -> x >= 24 && x < 26 && y >= 3 || z >= 30 && z < 32 && y >= 3 ? Lands.AIR : 9), Body.walker("frog", 0.6).pace("run", 0.2, 1.8).step(1)
                    .way(new Ways.Leap(1, far, 1, 1, 0, 0, 1.8, (l, up) -> 20)).done(), 8.5, GROUND, 14.5, goal(40.5, 44.5, 2), AT_ONCE);
            for (int i = 0; i < 400 && !w.journey.ready(); i++) w.tick();
            assertTrue(w.journey.ready(), w::at);
            for (final Leg leg : w.journey.legs()) if (!leg.way().foot) assertTrue(leg.far() <= far + 1e-9, () -> leg.far() + " of " + far);
        }
    }

    @Test
    void oneThatStoopsBeforeAPassageLooksAtOnce() {
        final Walk w = new Walk(flat((x, y, z) -> x >= 22 && x < 26 && y >= GROUND + 2 && y < GROUND + 8 ? Floors.SOLID : 9), frog(2.6), 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 200), w::at);
        for (int i = 0; i < 400; i++) w.tick();
        final int looks = w.looks.size();
        w.body = frog(1.2);
        w.journey.wears(w.body);
        for (int i = 0; i < 3; i++) w.tick();
        assertEquals(looks + 1, w.looks.size(), w::at);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), w::at);
    }

    @Test
    void itGoesByNoWayThatItMayNotNow() {
        final Walk w = frog(gap(0), 8.5);
        final Journey.Goal g = w.goal;
        w.goal = new Journey.Goal(g.x(), g.y(), g.z(), g.within(), g.pace(), null, Set.of("walk", "wade", "drop"));
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 200), w::at);
        w.goal = new Journey.Goal(g.x(), g.y(), g.z(), g.within(), g.pace(), null, Set.of("walk", "wade", "drop", "leap"));
        ready(w, 40);
        w.goal = new Journey.Goal(g.x(), g.y(), g.z(), g.within(), g.pace(), null, Set.of("walk", "wade", "drop"));
        for (int i = 0; i < 60; i++) w.tick();
        assertFalse(w.journey.ready(), "and once it may not any more, it does not wait for that");
    }

    @Test
    void oneThatStoopsOrGetsUpKeepsItsWayWhereThatHasTheRoom() {
        // a passage two high between z 16 and 34, and open ground round it
        final Lands.Drawn low = flat((x, y, z) -> x >= 22 && x < 26 && z >= 16 && z < 34 && y >= GROUND + 2 && y < GROUND + 6 ? Floors.SOLID : 9);
        for (final boolean roof : new boolean[] {false, true}) {
            final Walk w = new Walk(roof ? low : OPEN, frog(1.2), 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
            for (int i = 0; i < 20; i++) w.tick();
            w.body = frog(2.6);
            w.journey.wears(w.body);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 600), w::at);
            assertEquals(roof ? 2 : 1, w.looks.size(), w::at);
            w.ran(2);
        }
    }

    // ---- how it sets out ----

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
        for (int places = 5; places < 60; places += 3) { // the more it saw as it set out, the farther its first way leads; and then the answer is long in coming
            final Walk w = new Walk(winding, MAN, 12.5, GROUND, 18.5, goal(40.5, 30.5, 2), places);
            w.until(Journey.Now.UNDER_WAY, 60);
            w.places = 2;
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
        int guessed = 0;
        for (int places = 5; places < 150; places = places * 5 / 4 + 1) {
            final Walk w = new Walk(PIT, MAN, 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), places);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
            if (w.guessed > 0) assertEquals(GROUND, w.lowest, 1e-9, "it went down into the pit");
            guessed += w.guessed;
            w.ran(1);
        }
        assertTrue(guessed > 100, "it was on a guess for " + guessed + " ticks only, so this shows nothing");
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
        w.builds(OPEN);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), "once the walls are gone it finds that out");
    }

    @Test
    void aGoalElsewhereEndsTheWait() {
        final Walk w = new Walk(SHUT, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        w.until(Journey.Now.NO_WAY, 900);
        final int looks = w.looks.size();
        for (int i = 0; i < 400 && w.looks.size() < looks + 4; i++) w.tick();
        for (int i = 0; i < 25; i++) w.tick(); // the next look by itself is more than a hundred ticks off now
        assertEquals(Journey.Now.NO_WAY, w.journey.now());
        assertEquals(looks + 4, w.looks.size());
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
    void aGoalThatIsHereAndThereIsNotLookedForInEveryTick() {
        final Lands.Drawn wall = flat((x, y, z) -> x == 34 && z >= 12 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 4.5, GROUND, 30.5, goal(30.5, 30.5, 1), AT_ONCE);
        for (int i = 0; i < 100; i++) {
            w.goal = goal(i / 3 % 2 == 0 ? 30.5 : 44.5, 30.5, 1);
            w.tick();
        }
        assertTrue(w.looks.size() >= 5 && w.looks.size() <= 11, w.looks.size() + " looks in 100 ticks");
        assertTrue(w.trip.x > 15, "it came to " + w.trip.x);
    }

    @Test
    void itGoesOnAsItWentWhileItLooksAnew() {
        // where its goal goes, no straight line leads: a long wall stands before it, and the way is another altogether
        final Lands.Drawn wall = flat((x, y, z) -> x == 34 && z >= 12 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk slow = new Walk(wall, MAN, 4.5, GROUND, 30.5, goal(30.5, 30.5, 1), 60);
        for (int i = 0; i < 10; i++) slow.tick();
        slow.goal = goal(44.5, 36.5, 1);
        int stood = 0;
        while (slow.journey.now() == Journey.Now.UNDER_WAY && slow.ticks < 900) {
            slow.tick();
            if (slow.journey.pace() == 0) stood++;
        }
        assertEquals(Journey.Now.ARRIVED, slow.journey.now(), slow.at());
        assertTrue(stood <= 4, "it stood for " + stood + " ticks");
        assertEquals(2, slow.looks.size());
        assertTrue(slow.looks.get(1).search.looked() > 300, "its second look was over before it showed anything");
        slow.ran(1);
    }

    @Test
    void aGoalThatMovesTakesTheEndOfItsWayAlong() {
        final Walk w = new Walk(OPEN, MAN, 4.5, GROUND, 8.5, goal(20.5, 8.5, 1), AT_ONCE);
        double farthest = 0;
        for (int i = 0; i < 600 && (i < 200 || w.journey.now() != Journey.Now.ARRIVED); i++) {
            final double s = Math.min(200, i) / 200.0;
            w.goal = goal(20.5 + 20 * s, 8.5 + 26 * s * s, 1);
            w.tick();
            if (i > 100 && i < 200) farthest = Math.max(farthest, Math.hypot(w.goal.x() - w.trip.x, w.goal.z() - w.trip.z));
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        assertEquals(1, w.looks.size(), "a straight line is enough all the way");
        assertTrue(farthest < 24, "it was " + farthest + " blocks behind");
        w.ran();
    }

    @Test
    void whereNoLineLeadsOnAShortLookFromItsEndDoes() {
        // a wall with its goal before it, near its end; then the goal goes round that end
        final Lands.Drawn wall = flat((x, y, z) -> x == 30 && z >= 10 && z <= 44 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 6.5, GROUND, 24.5, goal(28.5, 12.5, 0.5), AT_ONCE);
        for (int i = 0; i < 10; i++) w.tick();
        w.goal = goal(32.5, 15.5, 0.5);
        for (int i = 0; i < 6; i++) {
            w.tick();
            assertTrue(w.journey.pace() > 0, "it stands before land that it knew: " + w.at());
        }
        assertEquals(2, w.looks.size());
        assertEquals(28.5, w.looks.get(1).ask.x0(), 1, "it looks from the end of its way, not from where it is");
        assertTrue(w.looks.get(1).search.looked() < 60, w.looks.get(1).search.looked() + " places for the end of a way");
        int stood = 0;
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 400) {
            w.tick();
            if (w.trip.x < 26 && w.journey.pace() == 0) stood++; // before the corner, where it may turn
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        assertEquals(0, stood, "ticks in which it stood");
        assertTrue(w.looks.size() <= 3, w.looks.size() + " looks, where one more may see whether there is a shorter way");
        w.ran(1);
    }

    /** A pocket open to the west, too large for a short look to find out of it. */
    private static final Lands.Drawn DEEP = flat((x, y, z) -> y >= GROUND && y < GROUND + 4 && (x == 30 && z >= 8 && z <= 40 || x >= 12 && x <= 30 && (z == 8 || z == 40)) ? Floors.SOLID : 9);

    @Test
    void aShortLookThatFindsNothingIsNotTheLastWord() {
        // its goal gets behind the wall that it stood before, and the short look for that is so slow that it is at the end of its way by then
        final Walk w = new Walk(DEEP, MAN, 14.5, GROUND, 24.5, goal(28.5, 24.5, 0.5), AT_ONCE);
        for (int i = 0; i < 10; i++) w.tick();
        w.goal = goal(32.5, 24.5, 0.5);
        w.places = 2;
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 1500) {
            w.tick();
            assertTrue(w.journey.now() != Journey.Now.NO_WAY, "it gives up after " + w.looks.get(w.looks.size() - 1).search.looked() + " places");
            if (w.looks.size() > 2) w.places = AT_ONCE;
        }
        assertEquals(300, w.looks.get(1).ask.most());
        assertTrue(w.looks.get(1).done() && !w.looks.get(1).route().found(), "its short look found a way, so this shows nothing");
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        w.ran(1);
    }

    @Test
    void theEndOfAWayThatIsCutIsLookedForNoMore() {
        final Lands.Drawn wall = flat((x, y, z) -> x == 30 && z >= 10 && z <= 44 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 6.5, GROUND, 24.5, goal(28.5, 12.5, 0.5), AT_ONCE);
        for (int i = 0; i < 10; i++) w.tick();
        w.goal = goal(32.5, 15.5, 0.5);
        w.places = 1;
        for (int i = 0; i < 6; i++) w.tick();
        assertEquals(2, w.looks.size());
        w.builds(flat((x, y, z) -> (x == 30 && z >= 10 && z <= 44 || x == 14 && z >= 8 && z <= 36) && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9));
        for (int i = 0; i < 14; i++) w.tick();
        assertFalse(w.looks.get(1).done(), "its short look was over before, so this shows nothing");
        assertTrue(w.looks.get(1).stopped);
        assertEquals(3, w.looks.size(), "it saw the wall and looks for no other way");
        w.places = AT_ONCE;
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 600), w.at());
        w.ran(1);
    }

    @Test
    void withAllPrecisionAStraightLineOverOpenLandIsEnough() {
        final Body exact = Body.walker("man", 0.6).pace("run", 0.2, 1.95).precision(1).done();
        for (int k = 0; k < 24; k++) {
            final double a = Math.toRadians(15 * k + 1);
            final Walk w = new Walk(OPEN, exact, 24.5, GROUND, 24.5, goal(24.5 + 18 * Math.cos(a), 24.5 + 18 * Math.sin(a), 1), AT_ONCE);
            for (int i = 0; i < 10; i++) w.tick();
            w.goal = goal(24.5 + 17 * Math.cos(a + 0.3), 24.5 + 17 * Math.sin(a + 0.3), 1);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), w.at());
            assertEquals(1, w.looks.size(), "at " + (15 * k + 1) + " degrees");
        }
    }

    @Test
    void itsWayIsNotTakenAlongThroughWaterThatASearchGoesRound() {
        final Lands.Drawn pond = flat((x, y, z) -> x >= 16 && x < 30 && z >= 20 && z < 29 && y == GROUND - 1 ? Floors.WATER : 9);
        final Walk w = new Walk(pond, MAN, 10.5, GROUND, 24.5, goal(15.2, 24.5, 0.5), AT_ONCE);
        for (int i = 0; i < 5; i++) w.tick();
        w.goal = goal(32.5, 24.5, 0.5);
        int wet = 0;
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 600) {
            w.tick();
            if (w.trip.y < GROUND) wet++;
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        assertTrue(wet < 50, "it waded for " + wet + " ticks, where the way round is much quicker");
    }

    /** A lake three deep across the land from x 24 on, with a step at its shore. */
    private static final Lands.Drawn LAKE = flat((x, y, z) -> {
        final int deep = x < 24 ? 0 : Math.min(3, x - 23);
        return y >= GROUND || deep == 0 ? 9 : y < GROUND - deep ? Floors.SOLID : Floors.WATER;
    });

    private static void pushedIn(final Walk w) {
        w.trip.x = 29.5;
        w.trip.y = GROUND - 3;
        w.soaked = true;
    }

    @Test
    void pushedIntoDeepWaterItComesOutAndGoesOn() {
        final Walk w = new Walk(LAKE, MAN, 20.5, GROUND, 8.5, goal(20.5, 40.5, 0.5), AT_ONCE);
        for (int i = 0; i < 40; i++) w.tick();
        pushedIn(w);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 600), w.at());
        assertTrue(w.trip.y == GROUND && w.trip.x < 24, w.at());
    }

    /** A lake as wide as the land, seen from its corner: the way leads back out and along the shore, and never straight over. */
    @Test
    void outOfDeepWaterItGoesByItsWayAndCutsNoCornerOfIt() {
        final Lands.Drawn bay = flat((x, y, z) -> {
            final int deep = x < 12 || z < 12 ? 0 : Math.min(3, Math.min(x, z) - 11);
            return y >= GROUND || deep == 0 ? 9 : y < GROUND - deep ? Floors.SOLID : Floors.WATER;
        });
        for (final int places : new int[] {AT_ONCE, 60}) { // a look that takes long, while the water carries it on
            final Walk w = new Walk(bay, MAN, 15.5, GROUND - 3, 24.5, goal(24.5, 8.5, 0.5), places);
            w.soaked = true;
            int in = 0;
            while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 600) {
                if (w.journey.legs().isEmpty()) w.trip.x += 0.05;
                w.tick();
                if (w.trip.y < GROUND - 1) in++;
            }
            assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
            assertTrue(in < 45, "it was under water for " + in + " ticks, " + w.at());
        }
    }

    // ---- down a sheer wall into deep water ----

    private static final int RIM = 30;
    /** As the pack's hound is: a stride of a block, no jump, and it breathes water. */
    private static final Body DIVER = Body.walker("diver", 0.8).pace("walk", 0.1, 0.95).pace("run", 0.32, 0.95).step(1).dives(4).done();

    /** A pool of 6 x 5 blocks, so deep, with sheer walls that end so many blocks over its water. */
    private static Lands.Drawn sheer(final int deep, final int over) {
        return (x, y, z) -> {
            final boolean in = x >= 20 && x < 26 && z >= 22 && z < 27;
            return in && y >= RIM - over - deep ? y < RIM - over ? Floors.WATER : Lands.AIR : y < RIM ? Floors.SOLID : Lands.AIR;
        };
    }

    /** One tick in the water as the server has it: it goes as if it stood on the bottom, and sinks as slowly as the game lets it. */
    private static void sinks(final Walk w) {
        final double was = w.trip.y;
        w.soaked = w.real.at((int) Math.floor(w.trip.x), (int) Math.floor(was), (int) Math.floor(w.trip.z)) == Floors.WATER;
        w.tick();
        if (w.soaked) w.trip.y = Math.max(w.trip.y, was - 0.025);
    }

    @Test
    void downASheerWallIntoDeepWaterItComesToWhomeverIsThere() {
        for (final int deep : new int[] {2, 5, 20}) {
            // at whoever stands on the bottom, or swims over that: the server says where the bottom lies under them
            final Walk w = new Walk(sheer(deep, 0), DIVER, 10.5, RIM, 24.5, new Journey.Goal(23.5, RIM - deep, 24.5, 1, "run"), AT_ONCE);
            w.bottom = RIM - deep;
            for (int i = 0; i < 60 + 45 * deep && (w.journey.now() != Journey.Now.ARRIVED || w.trip.y > RIM - deep); i++) sinks(w);
            assertEquals(Journey.Now.ARRIVED, w.journey.now(), deep + " deep: " + w.at());
            assertEquals(RIM - deep, w.trip.y, 1e-6, deep + " deep: " + w.at());
            assertEquals(1, w.looks.size(), deep + " deep: " + w.at());
            assertEquals(0, w.trip.bumps + w.trip.inside, deep + " deep: it ran into something"); // its head is under water, which the trial takes for harm
        }
    }

    @Test
    void outOfAPoolWithSheerWallsItRisesThoughItDoesNotJump() {
        for (final int deep : new int[] {2, 5, 20}) {
            final Walk w = new Walk(sheer(deep, 0), DIVER, 23.5, RIM - deep, 24.5, new Journey.Goal(36.5, RIM, 24.5, 1, "run"), AT_ONCE);
            w.bottom = RIM - deep;
            for (int i = 0; i < 100 + 10 * deep && w.journey.now() != Journey.Now.ARRIVED; i++) sinks(w);
            assertEquals(Journey.Now.ARRIVED, w.journey.now(), deep + " deep: " + w.at());
            assertEquals(1, w.looks.size(), deep + " deep: " + w.at());
        }
    }

    /** Its walls end a block over the water: it goes in, and does not come out again. There it goes to the side where they are, says that no way leads there, and does not look all over the pool at every turn. */
    @Test
    void whereTheWallsEndHigherThanTheWaterItStaysInThere() {
        final Walk in = new Walk(sheer(5, 1), DIVER, 10.5, RIM, 24.5, new Journey.Goal(23.5, RIM - 6, 24.5, 1, "run"), AT_ONCE);
        in.bottom = RIM - 6;
        for (int i = 0; i < 300 && in.journey.now() != Journey.Now.ARRIVED; i++) sinks(in);
        assertEquals(Journey.Now.ARRIVED, in.journey.now(), in.at());
        final Walk w = new Walk(sheer(5, 1), DIVER, 21.5, RIM - 6, 24.5, new Journey.Goal(36.5, RIM, 24.5, 1, "run"), AT_ONCE);
        w.bottom = RIM - 6;
        for (int i = 0; i < 400; i++) sinks(w);
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
        assertTrue(w.trip.x > 25 && w.trip.y < RIM - 1, w.at());
        assertTrue(w.looks.size() <= 6, w.at());
    }

    // ---- up a full block ----

    /** Ground that rises by a block every so many blocks from x 16 on, so many times. */
    private static Lands.Drawn terraces(final int wide, final int times) {
        return flat((x, y, z) -> y >= GROUND && y < GROUND + Math.max(0, Math.min(times, (x - 16 + wide) / wide)) && x >= 16 ? Floors.SOLID : 9);
    }

    @Test
    void itJumpsUpALedgeOutOfItsStride() {
        for (final String pace : new String[] {"walk", "run"}) {
            for (final int wide : new int[] {1, 2, 5}) {
                final Walk w = new Walk(terraces(wide, 4), SearchTest.COMMON, 8.5, GROUND, 24.5, new Journey.Goal(40.5, GROUND + 4, 24.5, 0.5, pace), AT_ONCE);
                assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
                final double says = w.looks.get(0).route().ticks();
                w.ran();
                assertEquals(1, w.looks.size(), "one look for all of it");
                assertTrue(Math.abs(w.ticks - says) < 0.15 * says, pace + " over steps " + wide + " wide: it says " + says + " ticks and takes " + w.ticks);
            }
        }
    }

    @Test
    void itComesUpUnderALowRoofAndHoweverSlowAndWideItIs() {
        // as a stair in a mine: two blocks over each step, and so three before the next
        final Lands.Drawn mine = (x, y, z) -> {
            final int floor = GROUND + Math.max(0, Math.min(6, x - 15));
            return y < floor || y >= floor + 2 && y < floor + 4 && !(y == floor + 2 && x >= 15 && x < 21) ? Floors.SOLID : Lands.AIR;
        };
        final Walk m = new Walk(mine, SearchTest.COMMON, 8.5, GROUND, 24.5, new Journey.Goal(36.5, GROUND + 6, 24.5, 0.5, "run"), AT_ONCE);
        assertEquals(Journey.Now.ARRIVED, m.until(Journey.Now.ARRIVED, 600), m.at());
        m.ran();
        for (final double wide : new double[] {0.4, 0.9, 1.4, 2.6}) {
            final Body slow = Body.walker("slow", wide).pace("creep", 0.04, 1.95).step(0.6).jump(1.25).done();
            final Walk w = new Walk(terraces(5, 2), slow, 12.5, GROUND, 24.5, new Journey.Goal(30.5, GROUND + 2, 24.5, 0.5, "creep"), AT_ONCE);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), wide + " wide: " + w.at());
            w.ran();
        }
    }

    @Test
    void outOfAPoolWithSteepBanksItRises() {
        final Lands.Drawn pool = flat((x, y, z) -> x >= 12 && x < 22 && z >= 20 && z < 28 && y < GROUND && y >= GROUND - 4 ? Floors.WATER : 9);
        for (final double bottom : new double[] {Double.NaN, GROUND - 4}) {
            final Walk w = new Walk(pool, SearchTest.COMMON, 16.5, GROUND - 4, 24.5, goal(36.5, 24.5, 0.5), AT_ONCE);
            w.soaked = true;
            w.bottom = bottom;
            while (w.trip.y != GROUND && w.ticks < 200) w.tick();
            assertTrue(w.ticks < 90, "it is still in there: " + w.at());
            w.soaked = false;
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
            assertEquals(1, w.looks.size());
        }
    }

    @Test
    void onAGuessItJumpsOnlyWhereItCanComeDownAgain() {
        // one ledge right before it, and a wall far off with a gap at its end: the look for the whole way takes long
        final Lands.Drawn land = flat((x, y, z) -> x >= 14 && y == GROUND || x == 34 && z < 44 && y > GROUND && y < GROUND + 5 ? Floors.SOLID : 9);
        for (final double drop : new double[] {3, 0}) {
            final Body body = Body.walker("common", 0.6).pace("run", 0.2, 1.95).step(0.6).jump(1.25).drop(drop).done();
            final Walk w = new Walk(land, body, 10.5, GROUND, 24.5, new Journey.Goal(42.5, GROUND + 1, 24.5, 0.5, "run"), 25);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
            assertTrue(w.guessed > 5 && (drop == 0 ? w.farthest < 14 : w.farthest > 16), "with a drop of " + drop + " it came to " + w.farthest + " in " + w.guessed + " ticks on a guess");
            assertEquals(1, w.looks.size(), "with a drop of " + drop);
        }
    }

    @Test
    void pushedOffTheFootOfALedgeItComesBackToThat() {
        // it jumps up on one block alone; right before that it is pushed aside, to where the wall is higher
        final Walk w = new Walk(flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + (z == 24 ? 1 : 3) ? Floors.SOLID : 9), SearchTest.COMMON, 14.5, GROUND, 24.5, new Journey.Goal(34.5, GROUND + 1, 24.5, 0.5, "run"), AT_ONCE);
        while (w.trip.x < 23.45) w.tick();
        w.trip.z += 0.9;
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
        assertEquals(GROUND + 1, w.trip.y);
        assertTrue(w.ticks < 180, w.at());
    }

    /** That land in one cube, with a block in it that has a floor so many sixteenths high and a rim about that: a hopper has 11, a cauldron 4. */
    private static Floors.Cube rimmed(final Lands.Drawn land, final int bx, final int by, final int bz, final int floor) {
        final Floors.Maker m = new Floors.Maker();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    if ((bx & ~15) + x == bx && (by & ~15) + y == by && (bz & ~15) + z == bz) {
                        m.add(x, z, y * 16 + floor - 1, y * 16 + floor, Floors.SOLID);
                        m.add(x, z, y * 16 + floor, y * 16 + 16, Floors.SOLID, 0, 0, 2, 16);
                        m.add(x, z, y * 16 + floor, y * 16 + 16, Floors.SOLID, 14, 0, 16, 16);
                        m.add(x, z, y * 16 + floor, y * 16 + 16, Floors.SOLID, 2, 0, 14, 2);
                        m.add(x, z, y * 16 + floor, y * 16 + 16, Floors.SOLID, 2, 14, 14, 16);
                    } else if (land.at((bx & ~15) + x, (by & ~15) + y, (bz & ~15) + z) == Floors.SOLID) m.add(x, z, y * 16, y * 16 + 16, Floors.SOLID);
                }
            }
        }
        return m.done();
    }

    @Test
    void ontoTheRimOfAHopperNobodyJumpsOrClimbs() {
        // it stands right before a ledge; where that is a wall two high, its step is far off
        final Body climbs = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(0.6).way(new Ways.Climb(1.25, 12)).done();
        for (final Body body : new Body[] {SearchTest.COMMON, climbs}) for (final int high : new int[] {1, 2}) for (final int floor : new int[] {11, 4}) {
            final Lands.Drawn land = flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + high || high == 2 && x == 23 && z == 40 && y == GROUND ? Floors.SOLID : 9);
            final Walk w = new Walk(land, body, 14.5, GROUND, 24.5, new Journey.Goal(30.5, GROUND + high, 24.5, 0.5, "run"), AT_ONCE);
            w.map.set(1, 1, 1, rimmed(land, 23, GROUND, 24, floor));
            w.real = (x, y, z) -> x == 23 && y == GROUND && z == 24 ? Floors.SOLID : land.at(x, y, z);
            final String says = (body == climbs ? "climbs" : "jumps") + " before " + high + " with a floor at " + floor + ": ";
            w.tick();
            w.tick();
            final Route r = w.looks.get(0).route();
            assertTrue(r.found() && r.legs().stream().noneMatch(l -> !l.way().foot && l.x1() == 23.5 && l.z1() == 24.5), says + r.legs());
            if (body == climbs) continue; // nobody plays that here
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), says + w.at());
            assertEquals(1, w.looks.size(), says);
        }
    }

    @Test
    void thrownOffAJumpOrAFallItGoesBackByNoPit() {
        // its way goes round the corner of a pit, and then up a ledge, or down one
        for (final int up : new int[] {1, -1}) for (final double[] by : new double[][] {{-1.5, -1.5}, {-2, -1}, {-2, -2}, {-2.2, -2.5}}) {
            final Lands.Drawn land = flat((x, y, z) -> {
                if (x >= 26 && z >= 23) return y < GROUND + up ? Floors.SOLID : Lands.AIR;
                return z < 24 && x >= 24 && x < 40 && y >= 3 ? Lands.AIR : 9;
            });
            final Body body = Body.walker("common", 0.6).pace("walk", 0.11, 1.95).step(0.6).jump(1.25).drop(3).done();
            final Walk w = new Walk(land, body, 23.5, GROUND, 14.5, new Journey.Goal(34.5, GROUND + up, 24.5, 0.5, "walk"), AT_ONCE);
            w.trip.yaw = 0;
            final String name = up > 0 ? "jump" : "drop";
            while (w.ticks < 300 && (w.journey.at() < 0 || !w.journey.legs().get(w.journey.at()).way().name.equals(name))) w.tick();
            w.trip.x += by[0];
            w.trip.z += by[1];
            for (int i = 0; i < 40 && (i < 3 || !w.trip.stands()); i++) w.trip.tick(w.trip.yaw, 0, 0, 1.95);
            assertEquals(GROUND, w.trip.y, "it was not thrown off the " + name + ": " + w.at());
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 500), "thrown off the " + name + " by " + by[0] + " " + by[1] + ": " + w.at());
        }
    }

    /** Ground that rises or falls by a block at x 24. */
    private static Lands.Drawn ledge(final int up) {
        return flat((x, y, z) -> x < 24 ? 9 : y < GROUND + up ? Floors.SOLID : Lands.AIR);
    }

    @Test
    void whatPushesItAsideAllTheWhileKeepsItFromNoJumpOrFall() {
        for (final int up : new int[] {1, -1}) {
            final Walk w = new Walk(ledge(up), SearchTest.COMMON, 18.5, GROUND, 24.5, new Journey.Goal(32.5, GROUND + up, 24.5, 1, "walk"), AT_ONCE);
            while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 600) {
                w.tick();
                if (w.trip.x > 21 && w.trip.x < 25.5 && !w.trip.hits(w.trip.x, w.trip.y, w.trip.z + 0.09)) w.trip.z += 0.09; // one that leans on it
            }
            assertEquals(Journey.Now.ARRIVED, w.journey.now(), "leaned on, " + up + ": " + w.at());
        }
        for (final int deep : new int[] {1, 4}) { // a current along the bank
            final Lands.Drawn pool = flat((x, y, z) -> x >= 12 && x < 22 && z >= 8 && z < 60 && y < GROUND && y >= GROUND - deep ? Floors.WATER : 9);
            final Walk w = new Walk(pool, SearchTest.COMMON, 19.5, GROUND - deep, 20.5, goal(36.5, 24.5, 0.5), AT_ONCE);
            w.soaked = true;
            w.bottom = GROUND - deep;
            while (w.trip.y < GROUND - 0.01 && w.ticks < 300) {
                w.tick();
                if (w.trip.y < GROUND - 0.1 && !w.trip.hits(w.trip.x, w.trip.y, w.trip.z + 0.07)) w.trip.z += 0.07;
            }
            assertTrue(w.ticks < 150, "in water " + deep + " deep: " + w.at());
        }
    }

    @Test
    void thrownBackFromAJumpOrAFallItGoesThereAgain() {
        for (final int up : new int[] {1, -1}) for (final double[] by : new double[][] {{-1.2, 0}, {-0.9, 0.8}, {0, 0.8}}) {
            final Walk w = new Walk(ledge(up), SearchTest.COMMON, 18.5, GROUND, 24.5, new Journey.Goal(32.5, GROUND + up, 24.5, 1, "run"), AT_ONCE);
            while (w.ticks < 300 && (w.journey.at() < 0 || w.journey.legs().get(w.journey.at()).way().foot)) w.tick();
            w.trip.x += by[0];
            w.trip.z += by[1];
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), w.at());
            assertEquals(1, w.looks.size(), "thrown by " + by[0] + " " + by[1] + " it looked for another way: " + w.at());
        }
    }

    @Test
    void whereTheLedgeGrowsBeforeItItGoesAnotherWay() {
        // the ledge ends at z 34, and level ground leads up to it there by a slab
        final Lands.Drawn land = flat((x, y, z) -> x >= 24 && y == GROUND && z < 34 ? Floors.SOLID : x >= 20 && x < 24 && y == GROUND && z == 33 ? Lands.SLAB : 9);
        final Walk w = new Walk(land, SearchTest.COMMON, 14.5, GROUND, 24.5, new Journey.Goal(34.5, GROUND + 1, 24.5, 0.5, "run"), AT_ONCE);
        while (w.trip.x < 21) w.tick();
        w.builds(flat((x, y, z) -> x == 24 && z < 33 && y == GROUND + 1 ? Floors.SOLID : land.at(x, y, z)));
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
        w.ran(1);
        assertTrue(w.ticks < 260, w.at());
    }

    @Test
    void whereNothingComesOfAJumpItGivesUp() {
        final Lands.Drawn told = flat((x, y, z) -> x >= 24 && y == GROUND ? Floors.SOLID : 9);
        final Walk w = new Walk(told, SearchTest.COMMON, 14.5, GROUND, 24.5, new Journey.Goal(34.5, GROUND + 1, 24.5, 0.5, "run"), AT_ONCE);
        w.real = flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 2 ? Floors.SOLID : 9); // which its map does not know
        while (w.journey.at() < 0 || !w.journey.legs().get(w.journey.at()).way().name.equals("jump")) w.tick();
        final int began = w.ticks;
        while (w.looks.size() < 2 && w.ticks < 500) w.tick();
        assertTrue(w.ticks - began < 75, "it looks anew only " + (w.ticks - began) + " ticks after it came to the foot of it");
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 500), w.at());
        assertTrue(w.looks.size() <= 4 && w.trip.y < GROUND + 1.3, w.at());
    }

    @Test
    void onceOutOfDeepWaterItCutsNoCornerThroughThat() {
        // the shore falls off at once, by two blocks at a time, which this one takes in its stride
        final Lands.Drawn bay = flat((x, y, z) -> {
            final int deep = x < 12 || z < 12 ? 0 : Math.min(4, 2 * (Math.min(x, z) - 11));
            return y >= GROUND || deep == 0 ? 9 : y < GROUND - deep ? Floors.SOLID : Floors.WATER;
        });
        final Walk w = new Walk(bay, Body.walker("long legs", 0.6).pace("run", 0.2, 1.95).step(2).done(), 15.5, GROUND - 4, 24.5, goal(24.5, 8.5, 0.5), AT_ONCE);
        w.soaked = true;
        while (w.trip.y < GROUND && w.ticks < 200) w.tick();
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 400) {
            w.tick();
            assertEquals(GROUND, w.trip.y, "it is in the water again: " + w.at());
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        assertEquals(1, w.looks.size());
    }

    @Test
    void whoWaitedOnTheShoreComesOutAgainAtOnce() {
        final Walk w = new Walk(LAKE, MAN, 16.5, GROUND, 24.5, goal(40.5, 24.5, 1), AT_ONCE); // whom it hunts swims
        for (int i = 0; i < 600; i++) w.tick();
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
        assertTrue(w.trip.y >= GROUND - 1, "it went in of itself: " + w.at());
        final int looks = w.looks.size();
        for (int i = 0; i < 170; i++) w.tick();
        assertTrue(w.looks.size() - looks <= 2, "it looks again and again: " + (w.looks.size() - looks));
        final double shore = w.trip.x;
        pushedIn(w);
        w.trip.x = shore + 3.5; // thrown in: farther than 4 blocks in a tick it would count as set elsewhere, and look anew for that
        assertTrue(w.trip.x > 26, "it is not in deep water: " + w.at());
        int in = 0;
        while (w.trip.y < GROUND - 1 && in < 400) {
            w.tick();
            in++;
        }
        assertTrue(in < 80, "it is out after " + in + " ticks: " + w.at());
    }

    /** Whom it hunts runs from side to side, so its way is another every other tick; and something holds it back, so that it comes on at two fifths of what it is told. */
    @Test
    void aGoalThatTurnsItAtEveryStepDoesNotMakeItStuck() {
        final Walk w = new Walk(OPEN, Body.walker("man", 0.6).pace("run", 0.2, 1.95).eager(1).done(), 20.5, GROUND, 24.5, goal(42.5, 24.5, 1), AT_ONCE);
        for (int i = 0; i < 160; i++) {
            w.goal = goal(42.5, 24.5 + 5 * Math.sin(i / 3.0), 1);
            final double x = w.trip.x;
            final double z = w.trip.z;
            w.tick();
            w.trip.x = x + 0.4 * (w.trip.x - x);
            w.trip.z = z + 0.4 * (w.trip.z - z);
            if (w.journey.pace() == 0) continue;
            final double there = Math.toDegrees(Math.atan2(-(w.goal.x() - x), w.goal.z() - z));
            assertTrue(Math.abs(Math.IEEEremainder(w.journey.course() - there, 360)) < 70, "it steps aside, and nothing is in its way: " + w.at());
        }
        assertEquals(1, w.looks.size());
        assertTrue(w.trip.x > 30, w.at());
    }

    @Test
    void whomItNeverCatchesUpWithDoesNotMakeItStuck() {
        final Walk w = new Walk(OPEN, MAN, 4.5, GROUND, 24.5, goal(14.5, 24.5, 1), AT_ONCE);
        w.able = 0.1;
        for (int i = 0; i < 290; i++) {
            w.goal = goal(14.5 + 0.1 * i, 24.5, 1);
            w.tick();
        }
        assertEquals(1, w.looks.size(), "ten blocks behind all the way, it thinks that it does not come on");
        assertTrue(w.trip.x > 31, w.at());
    }

    /** Two posts that no map knows of, one after the other: it gets past the second as it did past the first, though its goal is farther off by then. */
    @Test
    void whoStepsAsideOnceMayDoSoAgain() {
        final Walk w = new Walk(OPEN, MAN, 16.5, GROUND, 24.5, goal(28.5, 24.5, 1), AT_ONCE);
        w.real = flat((x, y, z) -> (x == 20 && z == 24 || x == 26 && z == 23) && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        int bumped = 0;
        while (w.trip.x < 27.5 && w.ticks < 400) {
            w.goal = goal(Math.min(44.5, 28.5 + 0.15 * w.ticks), w.trip.x < 20.5 ? 24.5 : 23.5, 1);
            w.tick();
            if (w.trip.bumps > 0 && w.trip.x < 21) bumped = w.trip.bumps;
        }
        assertTrue(bumped > 0 && w.trip.bumps > bumped, "it met only one of them, so this shows nothing: " + w.trip.bumps);
        assertTrue(w.trip.x >= 27.5, w.at());
        assertEquals(1, w.looks.size(), "it looked for another way instead");
    }

    @Test
    void itLeavesItsWayWhereItSeesItsGoalFrom() {
        // round the end of a wall; then its goal goes on, and from that end a line leads there, not only from where its goal was
        final Lands.Drawn wall = flat((x, y, z) -> x == 24 && z >= 10 && z <= 44 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 20.5, GROUND, 30.5, goal(26.5, 18.5, 0.5), AT_ONCE);
        for (int i = 0; i < 10; i++) w.tick();
        w.goal = goal(40.5, 10.5, 0.5);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
        assertEquals(1, w.looks.size());
        assertTrue(w.trip.gone < 41, "it went " + w.trip.gone + " blocks where 38 lead there");
        w.ran(1);
    }

    @Test
    void heldFastWhileItsGoalComesNearerItIsStuckAllTheSame() {
        final Walk w = new Walk(OPEN, MAN, 6.5, GROUND, 24.5, goal(44.5, 24.5, 1), AT_ONCE);
        for (int i = 0; i < 300 && w.journey.now() != Journey.Now.NO_WAY; i++) {
            w.goal = goal(44.5 - 0.1 * i, 24.5, 1);
            w.tick();
            w.trip.x = 6.5;
            w.trip.z = 24.5;
        }
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
    }

    @Test
    void ledAboutByItsGoalItTakesTheShorterWay() {
        // it can go round this wall at both ends. Its goal goes round the far one while it hardly comes on, and on to the near one
        final Lands.Drawn wall = flat((x, y, z) -> x == 24 && z >= 10 && z <= 38 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 16.5, GROUND, 30.5, goal(20.5, 14.5, 1), AT_ONCE);
        w.able = 0.01;
        final double[][] goes = {{20.5, 14.5}, {20.5, 7.5}, {28.5, 7.5}, {28.5, 37.5}};
        for (int k = 1; k < goes.length; k++) {
            for (int i = 1; i <= 100; i++) {
                final double s = i / 100.0;
                w.goal = goal(goes[k - 1][0] + (goes[k][0] - goes[k - 1][0]) * s, goes[k - 1][1] + (goes[k][1] - goes[k - 1][1]) * s, 1);
                w.tick();
            }
        }
        w.able = 9;
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
        assertTrue(w.trip.gone < 26, "it went " + w.trip.gone + " blocks, where 17 lead there round the near end");
        assertTrue(w.looks.size() <= 6, w.looks.size() + " looks");
        w.ran(1);
    }

    @Test
    void itKeepsToTheSideItTook() {
        // both ways round the wall are as long, and which is the shorter changes with every step of its goal
        final Lands.Drawn wall = flat((x, y, z) -> x == 24 && z >= 12 && z <= 36 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 14.5, GROUND, 24.5, goal(34.5, 24.5, 1), AT_ONCE);
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 600) {
            w.goal = goal(34.5, 24.5 + 5 * Math.sin(w.ticks / 8.0), 1);
            w.tick();
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        assertTrue(w.trip.gone < 40, "it went " + w.trip.gone + " blocks where 33 lead there");
        w.ran(1);
    }

    @Test
    void itDoesNotTurnRoundForAWayThatIsHardlyShorter() {
        // its goal goes round one end of the wall, until the way round the other is the shorter by a block or so of thirty
        final Lands.Drawn wall = flat((x, y, z) -> x == 24 && z >= 12 && z <= 36 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, MAN, 20.5, GROUND, 24.5, goal(20.5, 13.5, 1), AT_ONCE);
        w.able = 0.002;
        final double[][] goes = {{20.5, 13.5}, {22.5, 11.3}, {25.5, 11.3}, {28.5, 25}};
        for (int k = 1; k < goes.length; k++) {
            final int steps = k < 3 ? 100 : 8; // the last stretch so quickly that its next look finds it at rest
            for (int i = 1; i <= steps; i++) {
                final double s = i / (double) steps;
                w.goal = goal(goes[k - 1][0] + (goes[k][0] - goes[k - 1][0]) * s, goes[k - 1][1] + (goes[k][1] - goes[k - 1][1]) * s, 1);
                w.tick();
            }
        }
        for (int i = 0; i < 30; i++) w.tick();
        assertTrue(w.looks.size() >= 2, "it never looked whether there is a shorter way, so this shows nothing");
        w.able = 9;
        for (int i = 0; i < 40; i++) w.tick();
        assertTrue(w.trip.z < 22, "it turned round: " + w.at());
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), w.at());
    }

    @Test
    void howEagerItIsSaysWhenItTurnsToAGoalThatMoved() {
        for (final double eager : new double[] {0, 1}) {
            final Walk w = new Walk(OPEN, Body.walker("man", 0.6).pace("run", 0.2, 1.95).eager(eager).done(), 4.5, GROUND, 24.5, goal(26.5, 24.5, 1), AT_ONCE);
            for (int i = 0; i < 10; i++) w.tick();
            w.goal = goal(26.5, 27.5, 1); // three blocks aside, with some twenty to go
            for (int i = 0; i < 10; i++) w.tick();
            assertEquals(eager == 1, w.trip.z > 24.6, "eager " + eager + ": it came to " + w.trip.z);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), w.at());
        }
    }

    @Test
    void itLooksAtNoMorePlacesThanItsBodySays() {
        final Walk w = new Walk(POCKET, Body.walker("man", 0.6).pace("run", 0.2, 1.95).search(60).done(), 12.5, GROUND, 24.5, goal(40.5, 24.5, 2), AT_ONCE);
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 400), "sixty places do not lead out of the pocket");
        for (final Slow l : w.looks) assertTrue(l.search.looked() <= 60, l.search.looked() + " places");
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
        // its way leads down a ledge; right before that its goal goes elsewhere up there, behind a wall, and the answer comes for one who still stands above
        final Lands.Drawn ledge = flat((x, y, z) -> y >= GROUND && y < GROUND + (x == 11 && z >= 16 && z < 44 ? 6 : x < 20 ? 2 : x == 20 && z >= 40 ? 1 : 0) ? Floors.SOLID : 9);
        final Walk w = new Walk(ledge, MAN, 14.5, GROUND + 2, 24.5, goal(40.5, 24.5, 1), AT_ONCE);
        while (w.trip.x < 19.6 && w.ticks < 100) w.tick();
        assertEquals(1, w.looks.size());
        w.places = 4;
        w.goal = new Journey.Goal(8.5, GROUND + 2, 34.5, 1, "run");
        while (w.trip.y > GROUND && w.ticks < 200) w.tick();
        assertEquals(2, w.looks.size());
        assertFalse(w.looks.get(1).done(), "the answer came too soon to show anything");
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 900), w.at());
        assertEquals(GROUND + 2, w.trip.y, 1e-9);
        assertEquals(3, w.looks.size());
        w.ran();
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
        for (int i = 0; i < 4000; i++) {
            w.tick();
            w.trip.x = 8.5;
            w.trip.z = 24.5;
        }
        assertTrue(w.looks.size() < 40, w.looks.size() + " looks in " + w.ticks + " ticks");
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 600), "let go, it goes: " + w.at());
    }

    /** Three blocks in its way that no map knows of, as another mod's creature may be, and whom it hunts goes to and fro behind them. */
    @Test
    void aGoalOnTheMoveDoesNotKeepItBehindWhatNoMapKnows() {
        for (final double behind : new double[] {6, 12, 20}) {
            final Walk w = new Walk(OPEN, MAN, 18.5, GROUND, 24.5, goal(20 + behind, 24.5, 1), AT_ONCE);
            w.real = flat((x, y, z) -> x == 20 && z >= 23 && z <= 25 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
            while (w.trip.x < 21 && w.ticks < 1500) {
                w.goal = goal(20 + behind, 21.5 + Math.abs(0.216 * w.ticks % 12 - 6), 1);
                w.tick();
            }
            assertTrue(w.trip.x >= 21, behind + " blocks behind them: it never came past, " + w.at());
        }
    }

    /** Up on a step two blocks high: it climbs that at a walk, and at a run goes round by a stair, since that is sooner. */
    private static Walk upTheStep(final String pace) {
        final Lands.Drawn step = flat((x, y, z) -> y >= GROUND && y < GROUND + (x >= 24 ? 2 : x == 23 && z >= 33 ? 1 : 0) ? Floors.SOLID : 9);
        final Body two = Body.walker("two", 0.8).pace("walk", 0.05, 1.8).pace("run", 0.2, 1.8).step(1).drop(1).way(new Ways.Climb(2, 90)).done();
        return new Walk(step, two, 18.5, GROUND, 24.5, new Journey.Goal(34.5, GROUND + 2, 24.5, 1, pace), AT_ONCE);
    }

    /** On until it is there, at a pace that is another after so many ticks each; its climb is played in 90. */
    private static int ticksThere(final Walk w, final int turns) {
        int n = 0;
        while (w.journey.now() != Journey.Now.ARRIVED && n < 1500) {
            final String pace = n / turns % 2 == 0 ? "run" : "walk";
            w.goal = new Journey.Goal(w.goal.x(), w.goal.y(), w.goal.z(), w.goal.within(), pace);
            w.able = pace.equals("run") ? 0.2 : 0.05;
            w.tick();
            n++;
            if (!w.journey.ready()) continue;
            final Leg climb = w.journey.move();
            w.trip.x = climb.x1();
            w.trip.y = climb.y1();
            w.trip.z = climb.z1();
            w.journey.crossed();
            n += 90;
        }
        return n;
    }

    /** A tree goes from pace to pace, and each has a best way of its own: it must not turn round each time. */
    @Test
    void fromPaceToPaceItDoesNotGoToAndFroBetweenTwoWays() {
        for (final int turns : new int[] {5, 9}) {
            final Walk w = upTheStep("run");
            final int n = ticksThere(w, turns);
            assertTrue(n < 200, "another pace every " + turns + " ticks: it took " + n + ", " + w.at());
            assertEquals(1, w.looks.size(), "it keeps its way, and looks for no other");
        }
    }

    @Test
    void aPaceThatItHoldsHasItLookForABetterWayOnce() {
        final Walk w = upTheStep("walk");
        for (int i = 0; i < 10; i++) w.tick();
        assertEquals("climb", w.journey.move().way().name);
        w.goal = new Journey.Goal(34.5, GROUND + 2, 24.5, 1, "run");
        w.tick();
        w.tick();
        assertEquals(0.2, w.journey.pace(), 1e-9, "it runs at once, by the way it has");
        assertEquals(1, w.looks.size());
        for (int i = 0; i < 20; i++) w.tick();
        assertEquals(null, w.journey.move(), "running, it is there sooner by the stair");
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), w::at);
        assertEquals(2, w.looks.size());
        final Walk same = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, new Journey.Goal(40.5, GROUND, 24.5, 1, "walk"), AT_ONCE);
        for (int i = 0; i < 10; i++) same.tick();
        same.goal = new Journey.Goal(40.5, GROUND, 24.5, 1, "run");
        for (int i = 0; i < 60; i++) same.tick();
        assertEquals(2, same.looks.size(), "it finds none better, and that is that");
    }

    /** Up a flight of whole blocks and down one, another pace every nine ticks: what it was told first must not slow each ledge of it. */
    @Test
    void anotherPaceIsThatOfItsFallsAndItsJumpsToo() {
        final Body hopper = Body.walker("hopper", 0.6).pace("walk", 0.08, 1.8).pace("run", 0.2, 1.8).step(0.6).jump(1.25).drop(3).done();
        for (final boolean up : new boolean[] {true, false}) {
            final Lands.Drawn flight = flat((x, y, z) -> y >= GROUND && y < GROUND + Math.max(0, Math.min(6, up ? (x - 12) / 3 : (30 - x) / 3)) ? Floors.SOLID : 9);
            final int[] took = new int[2];
            for (int first = 0; first < 2; first++) {
                final Walk w = new Walk(flight, hopper, 8.5, GROUND + (up ? 0 : 6), 24.5, new Journey.Goal(36.5, GROUND + (up ? 6 : 0), 24.5, 1, first == 0 ? "run" : "walk"), AT_ONCE);
                while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 900) {
                    w.goal = new Journey.Goal(36.5, GROUND + (up ? 6 : 0), 24.5, 1, w.ticks / 9 % 2 == first ? "run" : "walk");
                    w.tick();
                }
                assertEquals(Journey.Now.ARRIVED, w.journey.now(), w::at);
                took[first] = w.ticks;
            }
            assertTrue(took[1] - took[0] <= 12, (up ? "up" : "down") + " the flight it took " + took[1] + " ticks where it walked first, and " + took[0] + " where it ran first");
        }
    }

    /** The answer to a look for one pace comes as it is told the other again, and in that very tick its goal has moved. */
    @Test
    void aWayThatIsMendedAsThePaceChangesIsGoneAtTheRightPace() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, new Journey.Goal(30.5, GROUND, 24.5, 1, "walk"), 0);
        w.tick();
        w.tick();
        w.looks.get(0).goes(AT_ONCE);
        w.goal = new Journey.Goal(42.5, GROUND, 24.5, 1, "run");
        w.tick();
        assertEquals(42.5, w.journey.aim().x1(), "its way was mended in that tick");
        for (int i = 0; i < 6; i++) {
            w.tick();
            assertEquals(0.2, w.journey.pace(), 1e-9, "it is told to run, tick " + i);
        }
        assertEquals(1, w.looks.size(), "and by no other look");
    }

    /** Its fast box fits through a gap one block high, its slow one does not; and up a flight it may not run. */
    @Test
    void anotherPaceKeepsTheWayOnlyWhereThatHasTheRoomAndIsNotTooSteep() {
        final Body low = Body.walker("low", 0.8).pace("walk", 0.05, 1.8).pace("run", 0.2, 0.9).step(1).drop(1).done();
        final Walk w = new Walk(flat((x, y, z) -> x == 28 && z < 40 && y >= GROUND + (z >= 23 && z <= 25 ? 1 : 0) && y < GROUND + 4 ? Floors.SOLID : 9), low, 18.5, GROUND, 24.5, goal(38.5, 24.5, 1), AT_ONCE);
        for (int i = 0; i < 10; i++) w.tick();
        assertEquals(1, w.looks.size());
        w.goal = new Journey.Goal(38.5, GROUND, 25.5, 1, "walk"); // the end of its way could be taken along: that is not enough
        for (int i = 0; i < 4; i++) w.tick();
        assertEquals(2, w.looks.size(), "it needs another way, and looks at once");
        final Body wary = Body.walker("wary", 0.8).pace("walk", 0.05, 1.8).pace("run", 0.2, 1.8).step(1).drop(1).steep(new Line.Steep(2, 4, 1, 4), 0.1).done();
        final Walk up = new Walk(flat((x, y, z) -> y >= GROUND && y < GROUND + Math.max(0, Math.min(8, x - 26)) ? Floors.SOLID : 9), wary, 24.5, GROUND, 24.5, new Journey.Goal(40.5, GROUND + 8, 24.5, 1, "walk"), AT_ONCE);
        for (int i = 0; i < 10; i++) up.tick();
        up.goal = new Journey.Goal(40.5, GROUND + 8, 24.5, 1, "run");
        double most = 0;
        for (int i = 0; i < 400 && up.trip.x < 33; i++) {
            up.tick();
            if (up.trip.x > 28 && i > 4) most = Math.max(most, up.journey.pace());
        }
        assertTrue(up.trip.x >= 33 && most <= 0.1 + 1e-9, "up the flight it ran at " + most + ", " + up.at());
    }

    /** The same three, and it is told to run and to walk by turns: each time that is another way, which begins anew. */
    @Test
    void anotherPaceDoesNotKeepItBehindWhatNoMapKnows() {
        for (final int turns : new int[] {7, 12, 16, 20, 26}) {
            final Walk w = new Walk(OPEN, MAN, 18.5, GROUND, 24.5, goal(40.5, 24.5, 1), AT_ONCE);
            w.real = flat((x, y, z) -> x == 20 && z >= 23 && z <= 25 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
            while (w.trip.x < 21 && w.ticks < 1500) {
                w.goal = new Journey.Goal(40.5, GROUND, 24.5, 1, w.ticks / turns % 2 == 0 ? "run" : "walk");
                w.tick();
            }
            assertTrue(w.trip.x >= 21, "another pace every " + turns + " ticks: it never came past, " + w.at());
        }
    }

    @Test
    void whoFallsOffWhereItWasThereGoesBackUp() {
        final Lands.Drawn cliff = flat((x, y, z) -> y >= GROUND && y < GROUND + (x >= 24 ? 6 : x >= 18 && z >= 30 ? x - 17 : 0) ? Floors.SOLID : 9);
        final Walk w = new Walk(cliff, MAN, 34.5, GROUND + 6, 24.5, new Journey.Goal(24.8, GROUND + 6, 24.5, 2, "run"), AT_ONCE);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 100));
        w.trip.x = 23.5;
        w.trip.y = GROUND;
        w.tick();
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 400), w.at());
        assertEquals(GROUND + 6, w.trip.y, 1e-9, "it stands below and thinks that it is there");
    }

    @Test
    void aWallBuiltAcrossItsWayIsGoneRound() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 1), AT_ONCE);
        for (int i = 0; i < 40; i++) w.tick();
        w.builds(flat((x, y, z) -> x == 26 && z > 10 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9));
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 600), w.at());
        assertEquals(2, w.looks.size());
        w.ran(1);
    }

    @Test
    void whoIsToComeNearerGoesOn() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 10), AT_ONCE);
        for (int i = 0; i < 40; i++) w.tick();
        w.goal = goal(40.5, 24.5, 5);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300));
        assertEquals(35.5, w.trip.x, 0.5);
        w.goal = goal(40.5, 24.5, 2);
        w.tick();
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 100));
        assertEquals(38.5, w.trip.x, 0.5);
    }

    @Test
    void toldToStandItStandsAndLooksForNothing() {
        final Walk w = new Walk(OPEN, MAN, 8.5, GROUND, 24.5, goal(40.5, 24.5, 1), AT_ONCE);
        for (int i = 0; i < 40; i++) w.tick();
        w.able = 0;
        w.tick();
        final double x = w.trip.x;
        for (int i = 0; i < 100; i++) {
            w.goal = new Journey.Goal(40.5, GROUND, 24.5 + i / 10.0, 1, "walk");
            w.tick();
        }
        w.goal = goal(40.5, 34.4, 1);
        assertEquals(x, w.trip.x, 1e-9);
        assertEquals(1, w.looks.size());
        w.able = 9;
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), w.at());
        assertEquals(1, w.looks.size(), "a straight line is enough from there");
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

    /** Set back in line with the way it is on, it would go by that as if it stood where that begins, and see nothing of what lies before it. */
    @Test
    void oneThatIsSetElsewhereForgetsItsWay() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).steep(new Line.Steep(3, 6, 1.5, 6), 0.2).done();
        final Lands.Drawn stairs = flat((x, y, z) -> y >= GROUND && y < GROUND + Math.min(5, 24 - x) ? Floors.SOLID : 9);
        final Walk w = new Walk(stairs, climber, 26.5, GROUND, 24.5, new Journey.Goal(44.5, GROUND, 24.5, 1, "run"), AT_ONCE);
        for (int i = 0; i < 30; i++) w.tick();
        assertEquals(Journey.Now.UNDER_WAY, w.journey.now());
        w.trip.x = 4.5;
        w.trip.y = GROUND + 5;
        double steep = 0;
        while (w.journey.now() != Journey.Now.ARRIVED && w.ticks < 400) {
            w.tick();
            if (steep == 0 && w.journey.ahead(6) == Follower.Ahead.STEEP) steep = w.trip.x;
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now());
        assertTrue(steep > 4 && steep < 15, "it saw the steps before it as it came to " + steep);
    }

    // ---- in an area ----

    private static final Area AREA = new Area(20.5, GROUND, 24.5, 14, 99, Double.NaN);

    private static Journey.Goal kept(final double x, final double z) {
        return new Journey.Goal(x, GROUND, z, 2, "run", AREA);
    }

    private static double off(final Walk w) {
        return off(w, AREA);
    }

    private static double off(final Walk w, final Area area) {
        return Math.hypot(w.trip.x - area.x(), w.trip.z - area.z());
    }

    /** Whom it follows runs out of its area, on along it, and back in. */
    @Test
    void itFollowsNobodyOutOfItsArea() {
        final Walk w = new Walk(OPEN, MAN, 10.5, GROUND, 24.5, kept(18.5, 24.5), AT_ONCE);
        double x = 18.5;
        for (int i = 0; i < 160; i++) {
            x = Math.min(42.5, x + 0.2);
            w.goal = kept(x, 24.5);
            w.tick();
            assertTrue(off(w) <= 12.1, "it is " + off(w) + " from home, " + w.at());
        }
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 100), w.at());
        assertTrue(w.trip.x > 30.5, "it does not come to its edge: " + w.at());
        final int before = w.looks.size();
        for (int i = 0; i < 100; i++) { // aside by 14 blocks
            w.goal = kept(42.5, Math.min(38.5, 24.5 + 0.2 * i));
            w.tick();
            assertTrue(off(w) <= 12.1, "it is " + off(w) + " from home, " + w.at());
        }
        assertTrue(Math.hypot(42.5 - w.trip.x, 38.5 - w.trip.z) < 16.6, "it does not go along with them inside, where 14 blocks from them is as near as it can come: " + w.at());
        assertTrue(w.looks.size() - before <= 8, (w.looks.size() - before) + " looks in 100 ticks");
        assertTrue(w.looks.stream().allMatch(l -> l.search.looked() < 60), "a look went all over its land");
        w.goal = kept(26.5, 34.5);
        w.tick();
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), w.at());
        w.ran();
        w.goal = kept(28.5, 24.5);
        w.tick();
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), w.at());
        for (int i = 0; i < 100; i++) { // on to half a block beyond the edge: near enough to them would be a block and a half inside
            w.goal = kept(Math.min(35.1, 28.5 + 0.2 * i), 24.5);
            w.tick();
            assertTrue(off(w) <= 12.1, "it is " + off(w) + " from home, " + w.at());
        }
    }

    /** Called away it goes wherever it is led; let go again it keeps to its area from then on. */
    @Test
    void whatKeepsItMayChangeOnItsWay() {
        final Walk w = new Walk(OPEN, MAN, 10.5, GROUND, 24.5, kept(44.5, 24.5), AT_ONCE);
        assertEquals(Journey.Now.NO_WAY, w.until(Journey.Now.NO_WAY, 300), w.at());
        w.goal = goal(44.5, 24.5, 2);
        assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 300), w.at());
        w.goal = goal(4.5, 24.5, 2);
        for (int i = 0; i < 60; i++) w.tick(); // it is inside by now, on a way that leads out on the other side
        assertTrue(off(w) < 13, w.at());
        w.goal = kept(4.5, 24.5);
        for (int i = 0; i < 200; i++) {
            w.tick();
            assertTrue(off(w) <= 12.5, "it is " + off(w) + " from home, " + w.at());
        }
        assertEquals(Journey.Now.NO_WAY, w.journey.now());
    }

    /** Its way leads round a wall beyond where its area lets it go, and its goal moves on: that way is not made longer, but left. */
    @Test
    void anAreaThatHoldsItAgainEndsTheWayThatLeadsOut() {
        final Walk w = new Walk(flat((x, y, z) -> x == 24 && z >= 15 && z < 38 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9), MAN, 16.5, GROUND, 30.5, goal(32.5, 30.5, 2), AT_ONCE);
        for (int i = 0; i < 12; i++) w.tick();
        w.goal = new Journey.Goal(32.5, GROUND, 26.5, 2, "run", new Area(24.5, GROUND, 24.5, 14, 99, Double.NaN));
        for (int i = 0; i < 400 && w.journey.now() != Journey.Now.ARRIVED; i++) {
            w.tick();
            assertTrue(off(w, w.goal.area()) <= 12.1, "it is " + off(w, w.goal.area()) + " from home, " + w.at());
        }
        assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
    }

    /** After it stood before its edge for long, a call has it off in the same tick. */
    @Test
    void calledAwayItDoesNotWaitOutItsTurn() {
        final Walk w = new Walk(OPEN, MAN, 10.5, GROUND, 24.5, kept(44.5, 24.5), AT_ONCE);
        for (int i = 0; i < 700; i++) w.tick();
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
        final int before = w.looks.size();
        w.goal = goal(44.5, 24.5, 2);
        w.tick();
        w.tick();
        assertEquals(before + 1, w.looks.size(), w.at());
    }

    /** Its only way leads round a wall that ends a hair before the edge. It cuts the corner there, and does not swing out over the edge. */
    @Test
    void roundACornerItKeepsInside() {
        final Lands.Drawn wall = flat((x, y, z) -> x == 24 && z >= 4 && z < 37 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        for (final double speed : new double[] {0.2, 0.35, 0.5}) {
            final Body quick = Body.walker("quick", 0.6).pace("run", speed, 1.95).turn(12).done();
            final Area area = new Area(24.5, GROUND, 24.5, 13.1, 99, Double.NaN);
            final Walk w = new Walk(wall, quick, 18.5, GROUND, 30.5, new Journey.Goal(30.5, GROUND, 30.5, 1, "run", area), AT_ONCE);
            for (int i = 0; i < 400 && w.journey.now() != Journey.Now.ARRIVED; i++) {
                w.tick();
                assertTrue(off(w, area) <= 13.1, speed + ": it is " + off(w, area) + " from home, " + w.at());
            }
            assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
        }
    }

    private static final Body CLIMBER = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();

    /** An area three blocks deep over the land with the passage. */
    private static Area deep(final Surface surface) {
        return new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(surface);
    }

    /** It sets out while nothing of its land is read, by a passage under a wall. Once that is read it leads under its floor, and it goes round above. */
    @Test
    void onceItsLandIsReadItLooksAnew() {
        for (final int after : new int[] {1, 10}) {
            final Surface surface = new Surface(24.5, 24.5, 40, null);
            final Walk w = new Walk(AreaFloorTest.PASSAGE, CLIMBER, 8.5, GROUND, 30.5, new Journey.Goal(40.5, GROUND, 30.5, 1, "run", deep(surface)), AT_ONCE);
            for (int i = 0; i < after; i++) w.tick();
            AreaFloorTest.reads(surface, AreaFloorTest.PASSAGE, 48, 48);
            double least = 99;
            for (int i = 0; i < 600 && w.journey.now() != Journey.Now.ARRIVED; i++) {
                w.tick();
                least = Math.min(least, w.trip.y);
            }
            assertEquals(Journey.Now.ARRIVED, w.journey.now(), w.at());
            assertTrue(least >= GROUND - 3, "it went down to " + least);
        }
    }

    /** Its goal goes down into the passage, not as deep as its floor: its way is not taken along to there, but ends two blocks before that. */
    @Test
    void itsWayIsNotTakenAlongDownToItsFloor() {
        final Area area = deep(AreaFloorTest.read(AreaFloorTest.PASSAGE, 48, 48, 24.5, 24.5, 40));
        final Walk w = new Walk(AreaFloorTest.PASSAGE, CLIMBER, 4.5, GROUND, 30.5, new Journey.Goal(11.5, GROUND, 30.5, 0.5, "run", area), AT_ONCE);
        for (int i = 0; i < 10; i++) w.tick();
        w.goal = new Journey.Goal(14.9, GROUND - 2, 30.5, 0.5, "run", area);
        for (int i = 0; i < 300; i++) {
            w.tick();
            assertTrue(w.trip.y >= GROUND - 1.5, w.at());
        }
        assertTrue(w.trip.x > 12.5, w.at());
    }

    /** It fell under its floor, and who it is after is nowhere it can come to: it comes up all the same, though that leads away from them. */
    @Test
    void fromUnderItsFloorItComesUpWhereverItsGoalIs() {
        final Area area = deep(AreaFloorTest.read(AreaFloorTest.PASSAGE, 48, 48, 24.5, 24.5, 40));
        final Walk w = new Walk(AreaFloorTest.PASSAGE, CLIMBER, 24.5, GROUND - 8, 30.5, new Journey.Goal(24.5, GROUND - 14, 36.5, 1, "run", area), AT_ONCE);
        for (int i = 0; i < 400; i++) w.tick();
        assertTrue(w.trip.y >= GROUND - 1.5, w.at());
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
    }

    /** Pushed a hair over the edge, with a step up before it: on that it is in, lifted out and in again. */
    @Test
    void aHairOutsideItGoesUpAStepAndIsIn() {
        final Body climber = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
        final Lands.Drawn stair = (x, y, z) -> y < (x >= 26 ? GROUND : GROUND + 1) || x == 22 && z >= 21 && z < 28 && y < GROUND + 6 ? Floors.SOLID : Lands.AIR; // and no straight line there
        final double off = Math.hypot(16, 20);
        for (final double more : new double[] {0.012, 0.03, 0.05, 0.3, -0.05, -0.1, -0.15}) {
            final Area area = new Area(10.5, GROUND - 20, 24.5, off - more, 99, Double.NaN);
            final Walk w = new Walk(stair, climber, 26.5, GROUND, 24.5, new Journey.Goal(14.5, GROUND + 1, 24.5, 1, "run", area), AT_ONCE);
            assertEquals(Journey.Now.ARRIVED, w.until(Journey.Now.ARRIVED, 200), more + " outside: " + w.at());
            assertTrue(w.looks.size() < 4, more + " outside: " + w.looks.size() + " looks");
        }
    }

    /** Set down outside, beside whom it is after: it goes in, though that leads away from them. */
    @Test
    void fromOutsideItComesInWhereverItsGoalIs() {
        final Walk w = new Walk(OPEN, MAN, 40.5, GROUND, 24.5, kept(44.5, 24.5), AT_ONCE);
        for (int i = 0; i < 200; i++) w.tick();
        assertTrue(off(w) <= 12.1, w.at());
        assertEquals(Journey.Now.NO_WAY, w.journey.now(), w.at());
        assertTrue(w.looks.size() < 8, w.looks.size() + " looks");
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
                for (final Body body : List.of(MAN, Body.walker("wide", 1.9).pace("run", 0.35, 2.4).turn(6).drop(1).done(), SearchTest.COMMON)) {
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
                        trip.tick(w.journey.yaw(), w.journey.course(), w.journey.pace(), body.paces.get(0).high(), w.journey.jumps());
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
