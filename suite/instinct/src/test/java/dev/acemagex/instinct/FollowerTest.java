package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.tool.Main;
import dev.acemagex.instinct.tool.Trip;
import dev.acemagex.instinct.tool.WayTrial;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Follower;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Following a route: the body is moved by {@link Trip} over the drawn blocks, which knows nothing of the map or the route. */
class FollowerTest {
    private static final int GROUND = 20;
    private static final Body MAN = Bodies.humanoid();
    private static final Body LESHY = Bodies.trial();
    private static final Lands.Drawn OPEN = SearchTest.flat((x, y, z) -> 9);

    /** A search, its route, and a body that sets out on it. */
    private static final class Walk {
        final Lands.Drawn land;
        final Floors map;
        final Body body;
        final Search.Ask ask;
        final Route route;
        final Follower follower;
        final Trip trip;
        Follower.Now now;
        int ticks;

        Walk(final Lands.Drawn land, final Body body, final Search.Ask ask, final double yaw) {
            this(land, SearchTest.map(land), body, ask, yaw);
        }

        Walk(final Lands.Drawn land, final Floors map, final Body body, final Search.Ask ask, final double yaw) {
            this.land = land;
            this.body = body;
            this.ask = ask;
            this.map = map;
            final Search s = new Search(map, body, ask);
            s.work(Integer.MAX_VALUE);
            route = s.route();
            follower = new Follower(map, body, ask, route);
            trip = new Trip(land, body, ask.x0(), ask.y0(), ask.z0(), yaw);
        }

        /** One tick, held to what every tick must keep. */
        Follower.Now tick() {
            final double was = trip.yaw;
            now = follower.tick(trip.x, trip.y, trip.z, trip.yaw);
            ticks++;
            assertTrue(Math.abs(Math.IEEEremainder(follower.yaw() - was, 360)) <= body.turn + 1e-9, "it turned " + (follower.yaw() - was));
            if (now == Follower.Now.GOES) {
                assertTrue(follower.pace() >= 0 && (follower.leg() == null || follower.pace() <= follower.leg().pace() + 1e-9), "faster than its leg: " + follower.pace());
                trip.tick(follower);
            }
            return now;
        }

        /** On until something else than going, or so many ticks. */
        Follower.Now goes(final int most) {
            for (int i = 0; i < most; i++) if (tick() != Follower.Now.GOES) return now;
            return Follower.Now.GOES;
        }
    }

    private static Search.Ask ask(final double x0, final double z0, final double x1, final double z1) {
        return new Search.Ask(x0, GROUND, z0, x1, GROUND, z1);
    }

    @Test
    void onTheFlatItGoesStraightThereAtItsBestPace() {
        final Walk w = new Walk(OPEN, LESHY, ask(8, 24, 40, 24), -90);
        w.goes(40);
        assertEquals("sprint", w.follower.pose().name());
        assertEquals(Follower.Now.THERE, w.goes(200));
        assertEquals(32 / 0.3502, w.ticks, 8);
        assertEquals(40, w.trip.x, 0.75 + 0.1);
        assertEquals(0, w.trip.turned, 1e-6);
    }

    @Test
    void itTurnsBeforeItGoesWhenItLooksTheOtherWay() {
        final Walk w = new Walk(OPEN, LESHY, ask(8, 24, 40, 24), 90);
        for (int i = 0; i < 25; i++) w.tick();
        assertEquals(8, w.trip.x, 0.01, "on the spot while it looks more than sixty degrees away");
        assertEquals(Follower.Now.THERE, w.goes(300));
        assertTrue(w.trip.turned >= 179 && w.trip.turned < 210, "right about, and a little to and fro: " + w.trip.turned);
        assertTrue(Math.abs(w.trip.z - 24) < 0.3, "it strayed to " + w.trip.z);
    }

    @Test
    void inTheAirItTakesABoxForTheRoomItHasThere() {
        final Walk w = new Walk(SearchTest.flat((x, y, z) -> y < GROUND + 5 ? 9 : Floors.SOLID), LESHY, ask(8, 24, 40, 24), 90);
        w.follower.tick(8, GROUND, 24, 90);
        assertEquals("walk", w.follower.pose().name(), "it turns on the spot, with room to stand up");
        w.follower.tick(8, GROUND + 0.4, 24, 90);
        assertEquals("jog", w.follower.pose().name(), "a little over the ground");
        w.follower.tick(8, GROUND + 1.2, 24, 90);
        assertEquals("sprint", w.follower.pose().name(), "well over it");
        w.follower.tick(8, GROUND + 1.7, 24, 90);
        assertEquals("sprint", w.follower.pose().name(), "with room for none of them, the lowest");
    }

    /** A corridor two wide with a corner: along x, then along z. */
    private static final Lands.Drawn CORNER = SearchTest.flat((x, y, z) -> y < GROUND || y >= GROUND + 6 || x >= 6 && x < 32 && z >= 9 && z < 11 || x >= 30 && x < 32 && z >= 9 && z < 40 ? 9 : Floors.SOLID);

    @Test
    void aWideBodyTakesANarrowCornerWithoutTouching() {
        final Walk w = new Walk(CORNER, LESHY, ask(8, 10, 31, 36), -90);
        assertTrue(w.route.found());
        assertEquals(Follower.Now.THERE, w.goes(600));
        assertEquals(0, w.trip.bumps);
        assertEquals(0, w.trip.inside);
    }

    @Test
    void howeverSlowlyItTurnsItNeverCirclesItsMark() {
        final Body slow = Body.walker("slow to turn", 0.8).pace("run", 0.35, 1).turn(1.5).done(); // a circle 13 blocks across the middle
        final Lands.Drawn bend = SearchTest.flat((x, y, z) -> x == 24 && z < 30 && y >= GROUND && y < GROUND + 5 ? Floors.SOLID : 9);
        final Walk w = new Walk(bend, slow, ask(20.5, 10.5, 28.5, 10.5), 0);
        assertTrue(w.route.found());
        assertEquals(Follower.Now.THERE, w.goes(900));
        assertTrue(w.trip.gone < 1.3 * w.route.legs().stream().mapToDouble(l -> l.far()).sum(), "it went " + w.trip.gone + " blocks");
        assertEquals(0, w.trip.bumps);
    }

    @Test
    void onceItGoesItComesToItsMarkWithoutStoppingToTurn() {
        final Body slow = Body.walker("slow to turn", 0.6).pace("run", 0.35, 1).turn(2).done();
        final Walk w = new Walk(OPEN, slow, ask(10.5, 24.5, 20.5, 24.5), 0);
        final double x = w.route.legs().get(0).x1();
        w.trip.x = x - 0.45; // right before the end, and looking 55 degrees past it
        w.trip.yaw = -90 + 55;
        for (int i = 0; i < 100 && w.tick() == Follower.Now.GOES; i++) {
            assertTrue(w.follower.pace() > 0, "it stands and turns, " + Math.hypot(x - w.trip.x, 24.5 - w.trip.z) + " from its mark");
        }
        assertEquals(Follower.Now.THERE, w.now);
    }

    @Test
    void itStopsAtAMoveFacesItAndGoesOnAfterIt() {
        final Lands.Drawn wall = SearchTest.flat((x, y, z) -> x >= 23 && x < 26 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, LESHY, ask(8, 24, 40, 24), 0);
        assertEquals(Follower.Now.CROSSES, w.goes(300));
        assertEquals("climb", w.follower.crossing().way().name);
        assertEquals(w.follower.crossing().x0(), w.trip.x, 0.05);
        assertEquals(w.follower.crossing().z0(), w.trip.z, 0.05);
        assertEquals(-90, Math.IEEEremainder(w.trip.yaw, 360), 1.01, "it faces the wall");
        w.trip.x = w.follower.crossing().x1();
        w.trip.y = w.follower.crossing().y1();
        w.follower.crossed();
        assertEquals(Follower.Now.CROSSES, w.goes(300));
        assertEquals("down", w.follower.crossing().way().name);
        w.trip.x = w.follower.crossing().x1();
        w.trip.y = w.follower.crossing().y1();
        w.follower.crossed();
        assertEquals(Follower.Now.THERE, w.goes(300));
    }

    @Test
    void pushedAsideBeforeAMoveItGoesBackToWhereThatBegins() {
        final Lands.Drawn wall = SearchTest.flat((x, y, z) -> x >= 23 && x < 26 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        final Walk w = new Walk(wall, LESHY, ask(8, 24, 40, 24), 0);
        assertEquals(Follower.Now.CROSSES, w.goes(300));
        w.trip.z += 1.2;
        assertEquals(Follower.Now.GOES, w.tick());
        assertEquals(Follower.Now.CROSSES, w.goes(100));
        assertEquals(w.follower.crossing().z0(), w.trip.z, 0.05);
        w.trip.z += 4;
        assertEquals(Follower.Now.ASKS, w.tick(), "that far off it looks for another way");
        assertEquals(Follower.Why.LOST, w.follower.why());
    }

    @Test
    void whereTheRouteEndsShortItAsksForAnother() {
        final Lands.Drawn shut = SearchTest.flat((x, y, z) -> x >= 23 && x < 26 && y >= GROUND && y < GROUND + 5 ? Floors.SOLID : 9);
        final Walk w = new Walk(shut, MAN, ask(8.5, 24.5, 40.5, 24.5), -90);
        assertFalse(w.route.found());
        assertEquals(Follower.Now.ASKS, w.goes(300));
        assertEquals(Follower.Why.SHORT, w.follower.why());
        assertEquals(22.5, w.trip.x, 0.3, "as near as it could");
    }

    @Test
    void heldFastItSaysSoSoon() {
        final Walk w = new Walk(OPEN, MAN, ask(8.5, 24.5, 40.5, 24.5), -90);
        w.goes(20);
        final double x = w.trip.x;
        final double z = w.trip.z;
        int held = 0;
        boolean aside = false;
        while (w.tick() == Follower.Now.GOES && held++ < 400) {
            aside |= Math.abs(Math.IEEEremainder(w.follower.course() - w.follower.yaw(), 360)) > 45;
            w.trip.x = x;
            w.trip.z = z;
        }
        assertEquals(Follower.Why.STUCK, w.follower.why());
        assertTrue(aside, "it tries a step aside first");
        assertTrue(held >= 20 && held < 120, "after " + held + " ticks");
    }

    @Test
    void aWallInItsWayStopsItBeforeItRunsIntoIt() {
        final Walk w = new Walk(OPEN, LESHY, ask(8, 24, 40, 24), -90);
        w.goes(20);
        assertFalse(w.follower.cut());
        for (int cy = 1; cy < 3; cy++) for (int cz = 0; cz < 3; cz++) w.map.set(1, cy, cz, Lands.cube(SearchTest.flat((x, y, z) -> x == 24 && y >= GROUND ? Floors.SOLID : 9), 1, cy, cz));
        w.goes(11);
        assertTrue(w.follower.cut(), "within half a second it has seen it");
        assertEquals(Follower.Now.ASKS, w.goes(300));
        assertEquals(Follower.Why.CHANGED, w.follower.why());
        assertTrue(w.trip.x < 24 - 0.95 && w.trip.x > 19, "it stopped at " + w.trip.x);
    }

    @Test
    void aWallFarAsideDoesNotTroubleIt() {
        final Walk w = new Walk(OPEN, LESHY, ask(8, 24, 40, 24), -90);
        for (int cy = 1; cy < 3; cy++) for (int cz = 0; cz < 3; cz++) w.map.set(1, cy, cz, Lands.cube(SearchTest.flat((x, y, z) -> z > 27 && y >= GROUND ? Floors.SOLID : 9), 1, cy, cz));
        assertEquals(Follower.Now.THERE, w.goes(300));
    }

    @Test
    void whereALeapWouldComeDownIsLookedAtAgain() {
        final Lands.Drawn gorge = SearchTest.flat((x, y, z) -> x >= 24 && x < 31 && y >= 3 ? Lands.AIR : 9);
        final Walk w = new Walk(gorge, LESHY, ask(8, 24, 44, 24), -90);
        assertTrue(w.route.legs().stream().anyMatch(l -> l.way().name.equals("leap")));
        final double to = w.route.legs().stream().filter(l -> l.way().name.equals("leap")).findFirst().orElseThrow().x1();
        for (int cx = 1; cx < 3; cx++) for (int cy = 0; cy < 3; cy++) for (int cz = 0; cz < 3; cz++) w.map.set(cx, cy, cz, Lands.cube((x, y, z) -> x >= to - 2 && x < to + 2 && y >= 3 ? Lands.AIR : gorge.at(x, y, z), cx, cy, cz));
        assertEquals(Follower.Now.ASKS, w.goes(300));
        assertEquals(Follower.Why.CHANGED, w.follower.why());
        assertTrue(w.follower.cut(), "it knew before it came to the edge");
        assertTrue(w.trip.y == GROUND, "it is still on this side");
    }

    @Test
    void theLandingIsLookedAtAtTheVeryLast() {
        final Lands.Drawn gorge = SearchTest.flat((x, y, z) -> x >= 24 && x < 31 && y >= 3 ? Lands.AIR : 9);
        final Walk w = new Walk(gorge, LESHY, ask(8, 24, 44, 24), -90);
        assertEquals(Follower.Now.CROSSES, w.goes(300));
        for (int cx = 1; cx < 3; cx++) for (int cy = 0; cy < 3; cy++) for (int cz = 0; cz < 3; cz++) w.map.set(cx, cy, cz, Lands.cube((x, y, z) -> x >= 24 && y >= 3 ? Lands.AIR : gorge.at(x, y, z), cx, cy, cz));
        assertEquals(Follower.Now.ASKS, w.tick());
        assertEquals(Follower.Why.CHANGED, w.follower.why());
    }

    @Test
    void knockedToTheFloorBelowItKnowsThatItIsLost() {
        final Walk w = new Walk(SearchTest.STOREYS, MAN, new Search.Ask(30.5, 30, 10.5, 10.5, 30, 10.5), 90);
        assertTrue(w.route.found());
        w.goes(20);
        w.trip.y = GROUND; // straight down: over the ground it is where it was
        assertEquals(Follower.Now.ASKS, w.goes(300));
        assertEquals(Follower.Why.LOST, w.follower.why());
        assertTrue(w.ticks < 60, "after " + w.ticks);
    }

    @Test
    void itTakesUpARouteWhereItIsByNow() {
        final Search.Ask ask = ask(8, 10, 31, 36);
        final Walk w = new Walk(CORNER, LESHY, ask, -90);
        w.trip.x = 29; // it went on while its route was looked for, almost to the corner
        assertEquals(Follower.Now.THERE, w.goes(600));
        assertTrue(w.trip.gone < 33, "it did not go back: " + w.trip.gone);
    }

    @Test
    void underALowRoofItIsAsLowAsItMustBe() {
        final Body crawls = Body.walker("crawls", 0.6).pace("crawl", 0.05, 0.9).pace("walk", 0.15, 1.8).done();
        final Lands.Drawn shut = SearchTest.flat((x, y, z) -> x >= 20 && x < 25 && y >= GROUND + 1 && y < GROUND + 9 ? Floors.SOLID : 9);
        final Walk w = new Walk(shut, crawls, ask(8.5, 24.5, 40.5, 24.5), -90);
        boolean crawled = false;
        while (w.tick() == Follower.Now.GOES && w.ticks < 900) crawled |= w.follower.pose().name().equals("crawl");
        assertEquals(Follower.Now.THERE, w.now);
        assertTrue(crawled);
        assertEquals("walk", w.follower.pose().name(), "and up again");
        assertEquals(0, w.trip.inside);
    }

    @Test
    void itStaysOnItsFeetAtTheEdge() {
        // a path two wide that turns, over nothing
        final Lands.Drawn path = (x, y, z) -> y < GROUND && (x >= 6 && x < 32 && z >= 9 && z < 11 || x >= 30 && x < 32 && z >= 9 && z < 42) ? Floors.SOLID : Lands.AIR;
        final Walk w = new Walk(path, LESHY, ask(8, 10, 31, 36), 180);
        assertTrue(w.route.found());
        assertEquals(Follower.Now.THERE, w.goes(900));
        assertEquals(0, w.trip.fell);
    }

    // ---- what a review found ----

    @Test
    void pastThinPostsItComesThere() {
        int ways = 0;
        for (int seed = 1; seed <= 40; seed++) {
            final int s = seed;
            final Lands.Drawn posts = SearchTest.flat((x, y, z) -> y == GROUND && (x * 7349 + z * 9151 + s * 3571) % 1009 * 31 % 100 < 4 ? Lands.POST : 9);
            for (final double wide : new double[] {0.6, 0.9, 1.9}) {
                final Body b = Body.walker("wide " + wide, wide).pace("walk", 0.1, 1.4).pace("run", 0.2, 1.4).done();
                final double off = b.wide > 1 ? 0 : 0.5; // two blocks wide it stands on corners
                final Walk w = new Walk(posts, b, ask(6 + off, 8 + seed % 30 + off, 40 + off, 38 - seed % 30 + off), -90);
                if (!w.route.found()) continue;
                ways++;
                assertEquals(Follower.Now.THERE, w.goes(900), () -> b.name + ", " + s + ": " + w.follower.why() + " at " + w.trip.x + " " + w.trip.z);
                assertEquals(0, w.trip.inside);
            }
        }
        assertTrue(ways > 90, "ways: " + ways);
    }

    @Test
    void offAnEdgeItComesDownOnTheLedgeBelow() {
        // the ledge is one wide and lies in the next cube, and beyond it there is nothing to stand on for thirteen blocks
        final Lands.Drawn ledge = (x, y, z) -> y < (x < 24 ? 19 : x == 24 ? 16 : 3) ? Floors.SOLID : Lands.AIR;
        for (final Body b : new Body[] {MAN, Bodies.hound()}) {
            final Walk w = new Walk(ledge, b, new Search.Ask(12.5, 19, 24.5, 24.5, 16, 40.5), -90);
            assertTrue(w.route.found());
            double spun = 0;
            while (w.tick() == Follower.Now.GOES && w.ticks < 600) if (w.trip.y < 18.5 && w.trip.y > 16.5) spun += Math.abs(w.follower.yaw() - w.trip.yaw);
            assertEquals(Follower.Now.THERE, w.now, b.name);
            assertEquals(16, w.trip.y);
            assertEquals(3, w.trip.fell, 1e-9);
            assertEquals(0, spun, "it does not turn about over where it lands");
        }
    }

    @Test
    void aMoveBeginsWhereItsLegDoes() {
        final Lands.Drawn ledge = SearchTest.flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        final Search.Ask up = new Search.Ask(23, GROUND, 24, 25, GROUND + 3, 24);
        final Walk w = new Walk(ledge, LESHY, up, -90);
        w.trip.x = 21.2; // it was pushed back while its route was looked for
        assertEquals(Follower.Now.GOES, w.tick(), "it goes there first");
        assertEquals(Follower.Now.CROSSES, w.goes(60));
        assertEquals(23, w.trip.x, 0.2);
        // the climb came to nothing: it is still at the foot of the wall
        w.follower.crossed();
        assertEquals(Follower.Now.ASKS, w.tick());
        assertEquals(Follower.Why.LOST, w.follower.why());
    }

    @Test
    void whoeverNeverTurnsToItsMoveDoesNotWaitForEver() {
        final Lands.Drawn ledge = SearchTest.flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 3 ? Floors.SOLID : 9);
        final Walk w = new Walk(ledge, LESHY, new Search.Ask(23, GROUND, 24, 25, GROUND + 3, 24), 30);
        Follower.Now now = Follower.Now.GOES;
        int n = 0;
        while (now == Follower.Now.GOES && n++ < 1000) now = w.follower.tick(23, GROUND, 24, 30);
        assertEquals(Follower.Now.ASKS, now);
        assertEquals(Follower.Why.STUCK, w.follower.why());
    }

    @Test
    void aLongTurnIsNotBeingStuck() {
        final Body long6 = Body.walker("six long", 1.9).length(6).pace("walk", 0.35, 3).done();
        assertTrue(180 / long6.turn > 300, "it takes that many ticks to turn about");
        final Walk w = new Walk(OPEN, long6, ask(8, 24, 40, 24), 90);
        assertEquals(Follower.Now.THERE, w.goes(900));
    }

    @Test
    void aPlaceThatIsNoNumberIsNowhere() {
        final Walk w = new Walk(OPEN, MAN, ask(8.5, 24.5, 40.5, 24.5), -90);
        w.goes(5);
        assertEquals(Follower.Now.ASKS, w.follower.tick(Double.NaN, GROUND, 24.5, -90));
        assertEquals(Follower.Why.LOST, w.follower.why());
    }

    @Test
    void itWaitsForTheCubesThatAreMissing() {
        for (final Body b : new Body[] {MAN, LESHY}) {
            final double off = b.wide > 1 ? 0 : 0.5; // two blocks wide it stands on corners
            final Walk known = new Walk(OPEN, b, ask(8 + off, 24 + off, 40 + off, 24 + off), -90);
            final Floors empty = new Floors(0, 0, 0, 3, 3, 3);
            final Follower f = new Follower(empty, b, known.ask, known.route);
            Follower.Now now = Follower.Now.GOES;
            int given = 0;
            int n = 0;
            while (now == Follower.Now.GOES && n++ < 500) {
                now = f.tick(known.trip.x, known.trip.y, known.trip.z, known.trip.yaw);
                if (f.wants() != null && n % 8 == 0) { // seven ticks late, each
                    final int[] c = f.wants();
                    empty.set(c[0], c[1], c[2], Lands.cube(OPEN, c[0], c[1], c[2]));
                    given++;
                }
                if (now == Follower.Now.GOES) known.trip.tick(f);
            }
            assertEquals(Follower.Now.THERE, now, b.name + ": " + f.why());
            assertTrue(given > 1);
        }
    }

    /** Lands on which a body came down in a pocket: it left its line in the air, or where one tick held two steps up. */
    @Test
    void onSteepGroundItStaysWhereItsLineLeads() {
        for (final int seed : new int[] {2, 32, 45, 52}) {
            final Lands.Heights h = Lands.trial().get("steep hills").apply(seed);
            comes(new Walk(Lands.drawn(h), Lands.floors(h, 112), Bodies.hound(), WayTrial.across(h, seed), -90), "steep hills " + seed);
        }
        // and one whose circle took it to where it could not go on from
        final Lands.Heights hills = Lands.trial().get("steep hills").apply(10);
        comes(new Walk(Lands.drawn(hills), Lands.floors(hills, 112), Bodies.leshy(), WayTrial.across(hills, 10), -90), "steep hills 10");
        for (final int seed : new int[] {28, 29}) {
            final Lands.Drawn d = Lands.deep().get("caverns on three floors").apply(seed);
            final Floors f = Lands.floors(d, 96, 112, 96);
            comes(new Walk(d, f, Bodies.hound(), WayTrial.between(d, f, Bodies.hound(), seed), -90), "caverns " + seed);
        }
        final Lands.Drawn d = Lands.deep().get("overhangs and a stream").apply(17);
        final Floors f = Lands.floors(d, 96, 112, 96);
        comes(new Walk(d, f, MAN, WayTrial.between(d, f, MAN, 17), -90), "overhangs 17");
    }

    @Test
    void closeToItsGoalIsNotThereWhileItStandsTwoHigher() {
        // a tenth of a block from the end a hair of its box still lies on the corner of a block two up
        final Lands.Drawn d = Lands.deep().get("overhangs and a stream").apply(83);
        final Floors f = Lands.floors(d, 96, 112, 96);
        comes(new Walk(d, f, Bodies.leshy(), WayTrial.between(d, f, Bodies.leshy(), 83), -90), "overhangs 83");
    }

    private static void comes(final Walk w, final String land) {
        assertTrue(w.route.found(), land);
        while (w.goes(3000) == Follower.Now.CROSSES) {
            w.trip.x = w.follower.crossing().x1();
            w.trip.y = w.follower.crossing().y1();
            w.trip.z = w.follower.crossing().z1();
            w.follower.crossed();
        }
        assertEquals(Follower.Now.THERE, w.now, () -> land + ": " + w.follower.why() + " at " + w.trip.x + " " + w.trip.y + " " + w.trip.z);
        assertEquals(0, w.trip.inside, land);
    }

    /** The long trial, short: everybody comes there on every kind of land, never inside anything ({@code node tools/instinct.js way} runs it long). */
    @Test
    void everybodyComesThereOnEveryKindOfLand() {
        final ByteArrayOutputStream said = new ByteArrayOutputStream();
        assertEquals(0, Main.run(new String[] {"way", "3"}, new PrintStream(said, true, StandardCharsets.UTF_8)), () -> said.toString(StandardCharsets.UTF_8));
        assertTrue(said.toString(StandardCharsets.UTF_8).contains("a gorge 7 wide"));
    }

    @Test
    void theCommandSaysSoWhenItsLandIsMissing() {
        final ByteArrayOutputStream said = new ByteArrayOutputStream();
        assertEquals(1, Main.run(new String[] {"way", "0", "no/such/folder"}, new PrintStream(said, true, StandardCharsets.UTF_8)));
        assertTrue(said.toString(StandardCharsets.UTF_8).contains("land.txt"), said.toString(StandardCharsets.UTF_8));
    }
}
