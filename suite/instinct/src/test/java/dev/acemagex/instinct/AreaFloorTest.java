package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.tool.WayTrial;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Surface;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** The floor of an area holds a search as its edge does: by the bare land over each place, read from the drawn land itself. */
class AreaFloorTest {
    private static final int GROUND = 20;
    private static final Body CLIMBER = Body.walker("climber", 0.6).pace("run", 0.2, 1.95).step(1).done();
    /** A wall across the land that is open far to the south, and a passage under it, eight deep, whose mouths alone are open to the sky. No height is read over those. */
    static final Lands.Drawn PASSAGE = SearchTest.flat((x, y, z) -> {
        final int deep = Math.max(0, Math.min(8, Math.min(x - 12, 36 - x)));
        if (deep > 0 && z >= 28 && z < 33 && y >= GROUND - deep && y < GROUND - deep + 3) return Lands.AIR;
        return x == 24 && z < 42 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9;
    });

    /** Reads all the land about a home, as wide as it is drawn; beyond that it goes on as at its end. */
    static Surface read(final Lands.Drawn land, final int wide, final int high, final double x, final double z, final double radius) {
        final Surface s = new Surface(x, z, radius, null);
        reads(s, land, wide, high);
        return s;
    }

    /** Reads all of it that is still to be read. */
    static void reads(final Surface s, final Lands.Drawn land, final int wide, final int high) {
        while (s.unread() > 0) {
            s.more(new Surface.Land() {
                @Override
                public boolean ready(final int cx, final int cz) {
                    return true;
                }

                @Override
                public int top(final int bx, final int bz) {
                    int y = high;
                    while (y > 0 && land.at(Math.clamp(bx, 0, wide - 1), y - 1, Math.clamp(bz, 0, wide - 1)) == Lands.AIR) y--;
                    return y;
                }
            });
        }
    }

    private static Route find(final Lands.Drawn land, final Search.Ask ask) {
        return find(land, CLIMBER, ask);
    }

    private static Route find(final Lands.Drawn land, final Body body, final Search.Ask ask) {
        final Search s = new Search(SearchTest.map(land), body, ask);
        s.work(Integer.MAX_VALUE);
        return s.route();
    }

    /** Whether every point of a way is inside. Its lines are looked at where they come to other ground, so by a hair less than a block. */
    private static boolean inside(final Route r, final Area area) {
        final Area hair = area.inside(-0.75);
        for (final Leg l : r.legs()) {
            for (int i = 0; i <= 100; i++) {
                final double share = i / 100.0;
                if (!hair.holds(l.x0() + (l.x1() - l.x0()) * share, l.under()[(int) Math.round(share * (l.under().length - 1))] / 16.0, l.z0() + (l.z1() - l.z0()) * share)) return false;
            }
        }
        return true;
    }

    @Test
    void whereTheShortestLeadsUnderItItFindsALongerOneAbove() {
        final Area area = new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(read(PASSAGE, 48, 48, 24.5, 24.5, 40));
        final Search.Ask straight = new Search.Ask(8.5, GROUND, 30.5, 40.5, GROUND, 30.5);
        final Search.Ask aslant = new Search.Ask(8.5, GROUND, 24.5, 40.5, GROUND, 36.5);
        assertEquals(1, find(PASSAGE, straight).looked(), "straight through, where nothing keeps it");
        assertTrue(find(PASSAGE, aslant).looked() > 1);
        for (final Search.Ask ask : List.of(straight, aslant)) {
            final Route any = find(PASSAGE, ask);
            assertTrue(any.found() && !inside(any, area), "the shortest leads through the passage");
            final Route sphere = find(PASSAGE, ask.in(new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN)));
            assertEquals(any.legs(), sphere.legs(), "with no land to go by nothing is cut off");
            final Route unread = find(PASSAGE, ask.in(new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(new Surface(24.5, 24.5, 40, null))));
            assertEquals(any.legs(), unread.legs(), "nor with none of it read");
            final Route r = find(PASSAGE, ask.in(area));
            assertTrue(r.found(), r.why().toString());
            assertTrue(inside(r, area) && r.ticks() > any.ticks(), "it leads under its floor");
        }
    }

    /** With no way round the wall above, the passage is none either. */
    @Test
    void whereOnlyAWayUnderItLeadsItStaysAbove() {
        final Lands.Drawn wall = (x, y, z) -> x == 24 && z >= 42 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : PASSAGE.at(x, y, z);
        final Area area = new Area(24.5, GROUND, 24.5, 22, 3, Double.NaN).on(read(PASSAGE, 48, 48, 24.5, 24.5, 22));
        final Search.Ask ask = new Search.Ask(8.5, GROUND, 24.5, 38.5, GROUND, 30.5);
        assertTrue(find(wall, ask).found());
        final Route r = find(wall, ask.in(area));
        assertEquals(Route.Why.KEPT_IN, r.why());
        assertTrue(inside(r, area) && !r.legs().isEmpty());
    }

    /** Nobody is met under its floor, and that is known before it has looked all over its land. */
    @Test
    void toAGoalUnderItItComesAsNearAsItMay() {
        final Area area = new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(read(PASSAGE, 48, 48, 24.5, 24.5, 40));
        final Search.Ask down = new Search.Ask(8.5, GROUND, 24.5, 24.5, GROUND - 8, 30.5);
        assertTrue(find(PASSAGE, down).found());
        final Route r = find(PASSAGE, down.in(area));
        assertEquals(Route.Why.KEPT_IN, r.why());
        assertTrue(inside(r, area) && !r.legs().isEmpty());
        assertTrue(r.looked() < 100, r.looked() + " places");
    }

    /** Its goal lies a block above its floor, and a straight line leads there: it ends before that all the same, as every way. */
    @Test
    void straightThereItKeepsOffTheFloorToo() {
        final Area area = new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(read(PASSAGE, 48, 48, 24.5, 24.5, 40));
        final Search.Ask in = new Search.Ask(8.5, GROUND, 30.5, 14.5, GROUND - 2, 30.5, 0, null, null, 20000);
        assertTrue(find(PASSAGE, in).found());
        final Route r = find(PASSAGE, in.in(area));
        assertTrue(!r.found() && !r.legs().isEmpty(), r.why().toString());
        assertEquals(GROUND - 1, r.legs().get(r.legs().size() - 1).y1(), "half of the three blocks is as deep as it may stay");
    }

    /** It stands under its floor already, as one that fell: it comes up by any way, straight if that leads up. */
    @Test
    void fromUnderItItComesUpStraight() {
        final Area area = new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(read(PASSAGE, 48, 48, 24.5, 24.5, 40));
        final Route r = find(PASSAGE, new Search.Ask(24.5, GROUND - 8, 30.5, 8.5, GROUND, 30.5).in(area));
        assertTrue(r.found(), r.why().toString());
        assertEquals(1, r.looked(), "a line leads straight there");
    }

    /** A hole beside it leads down into a cave and out of that by stairs: it does not let itself fall there, though it stands well above its floor. */
    @Test
    void itDoesNotLetItselfFallUnderIt() {
        final Body falls = Body.walker("falls", 0.6).pace("run", 0.2, 1.95).step(1).drop(4).done();
        final Lands.Drawn cave = SearchTest.flat((x, y, z) -> {
            final int deep = x == 13 ? 4 : x > 13 && x < 36 ? Math.min(4, 36 - x) : 0;
            if (deep > 0 && z >= 28 && z < 33 && y >= GROUND - deep && y < (x == 13 ? GROUND : GROUND - deep + 3)) return Lands.AIR;
            return x == 24 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9;
        });
        final Area area = new Area(24.5, GROUND, 24.5, 40, 3, Double.NaN).on(read(cave, 48, 48, 24.5, 24.5, 40));
        final Search.Ask ask = new Search.Ask(8.5, GROUND, 30.5, 40.5, GROUND, 30.5);
        assertTrue(find(cave, falls, ask).legs().stream().anyMatch(l -> l.way().name.equals("drop")), "the one way to the other side leads down the hole");
        final Route r = find(cave, falls, ask.in(area));
        assertTrue(!r.found() && inside(r, area), r.why().toString());
    }

    /** Deep under level ground, between two shafts: near to either it may be there, and between two places side by side it is near to neither. That is no step, and no sign that the land has changed. */
    @Test
    void betweenTwoPlacesItMayNotBeEither() {
        final Lands.Drawn shafts = SearchTest.flat((x, y, z) -> y >= GROUND - 6 && (y < GROUND - 3 && z == 25 && x >= 10 && x < 40 || z == 24 && (x == 16 || x == 32)) ? Lands.AIR : 9);
        final Search.Ask through = new Search.Ask(18.5, GROUND - 6, 25.5, 30.5, GROUND - 6, 25.5);
        assertTrue(find(shafts, through).found());
        final Area area = new Area(24.5, GROUND, 24.5, 40, 5, Double.NaN).on(read(shafts, 48, 48, 24.5, 24.5, 40));
        assertTrue(area.holds(23.5, GROUND - 6, 25.5) && area.holds(24.5, GROUND - 6, 25.5) && !area.holds(24, GROUND - 6, 25.5));
        assertEquals(Route.Why.KEPT_IN, find(shafts, through.in(area)).why());
    }

    /** Half a block under its floor, past a corner with a slab on either side: over those it is inside for a moment, and then out again. That is no step, and no sign that the land has changed. */
    @Test
    void fromUnderItNoStepLeadsInAndOutAgain() {
        final Lands.Drawn bend = SearchTest.flat((x, y, z) -> {
            final int deep = z == 25 && x >= 10 && x < 20 ? 6 : z == 26 && x >= 20 && x < 35 ? Math.min(6, 35 - x) : 0;
            if (deep > 0 && y >= GROUND - deep && y < GROUND - deep + 3) return Lands.AIR;
            if (x == 20 && z == 25 || x == 19 && z == 26) return y == GROUND - 6 ? Lands.SLAB : y > GROUND - 6 && y < GROUND - 3 ? Lands.AIR : 9;
            return 9;
        });
        final Search.Ask up = new Search.Ask(12.5, GROUND - 6, 25.5, 38.5, GROUND, 26.5);
        assertTrue(find(bend, up).found());
        final Area area = new Area(24.5, GROUND, 24.5, 40, 5.5, Double.NaN).on(read(bend, 48, 48, 24.5, 24.5, 40));
        assertEquals(Route.Why.KEPT_IN, find(bend, up.in(area)).why());
    }

    /** Far off, as one that was called away and let go: out there no height is read, so nothing says that it may not be there. Coming nearer it stands on the top that it is to leave alone, and goes on, down into its cave. */
    @Test
    void fromFarOutsideItComesInOverTheTop() {
        final Lands.Drawn cave = SearchTest.flat((x, y, z) -> {
            final int deep = Math.max(0, Math.min(10, 24 - x));
            if (deep > 0 && x >= 6 && (z == 25 || x < 13 && z >= 22 && z < 28) && y >= GROUND - deep && y < GROUND - deep + 3) return Lands.AIR;
            return x == 30 && z < 34 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9;
        });
        final Area area = new Area(8.5, GROUND - 10, 24.5, 6, Double.NaN, 5).on(read(cave, 48, 48, 8.5, 24.5, 6));
        assertTrue(Double.isNaN(area.land().lowest(44.5, 25.5)), "no height is read out there");
        final Search.Ask in = new Search.Ask(44.5, GROUND, 25.5, 8.5, GROUND - 10, 24.5);
        assertTrue(find(cave, in).found());
        final Route r = find(cave, in.in(area));
        assertTrue(r.found(), r.why().toString());
    }

    /** One that lives above comes back from there by the only way, a passage that would lie under its floor if it were not outside. */
    @Test
    void outsideTheEdgeThereIsNoFloor() {
        final Lands.Drawn passage = (x, y, z) -> x == 24 && z >= 42 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : PASSAGE.at(x, y, z);
        final Search.Ask back = new Search.Ask(42.5, GROUND, 24.5, 8.5, GROUND, 24.5);
        final Area area = new Area(8.5, GROUND, 24.5, 6, 3, Double.NaN).on(read(passage, 48, 48, 8.5, 24.5, 6));
        final Route r = find(passage, back.in(area));
        assertTrue(r.found(), r.why().toString());
        assertTrue(r.legs().stream().anyMatch(l -> Arrays.stream(l.under()).anyMatch(h -> h < (GROUND - 3) * 16)), "another way leads there");
    }

    /** It begins inside, and a ledge toward home lifts it over the edge, which that lets pass. Behind it a shaft leads down under its floor: that holds it there all the same. */
    @Test
    void liftedOverTheEdgeItIsStillAboveItsFloor() {
        final Lands.Drawn shaft = (x, y, z) -> {
            if (x < 1 || z < 1 || z >= 47) return Floors.SOLID;
            if (x < 15) return y < 4 ? Floors.SOLID : Lands.AIR;
            if (z == 25 && (x <= 24 && y >= GROUND - 5 && y < GROUND - 2 || x == 24 && y >= GROUND - 5)) return Lands.AIR;
            if (x >= 23 && x < 40 && (z == 24 || z == 26 || x == 23 || x == 39)) return y < GROUND + 7 ? Floors.SOLID : Lands.AIR;
            return y < (x == 25 ? GROUND + 1 : GROUND) ? Floors.SOLID : Lands.AIR;
        };
        final Body falls = Body.walker("falls", 0.6).pace("run", 0.2, 1.95).step(1).drop(12).done();
        final Search.Ask down = new Search.Ask(26.5, GROUND, 25.5, 10.5, 4, 25.5);
        assertTrue(find(shaft, falls, down).found());
        final Area area = new Area(10.5, 4, 25.5, 22.65, 3, Double.NaN).on(read(shaft, 48, 48, 10.5, 25.5, 22.65));
        assertTrue(area.holds(26.5, GROUND, 25.5) && !area.near(25.5, GROUND + 1, 25.5) && area.near(24.5, GROUND - 5, 25.5), "the ledge alone is outside the edge");
        assertEquals(Route.Why.KEPT_IN, find(shaft, falls, down.in(area)).why());
    }

    /** The goal itself is just beyond, and a place that is near enough to it is not: that is no goal outside, for which it would stop at the wall before it. */
    @Test
    void aGoalJustBeyondItIsReachedAllTheSame() {
        final Lands.Drawn above = SearchTest.flat((x, y, z) -> x == 24 && z >= 14 && z < 35 && y >= GROUND && y < GROUND + 4 ? Floors.SOLID : 9);
        final Area up = new Area(24.5, GROUND, 24.5, 40, 1, Double.NaN).on(read(above, 48, 48, 24.5, 24.5, 40));
        assertEquals(Route.Why.NONE, find(above, new Search.Ask(18.5, GROUND, 24.5, 25, GROUND - 1.6, 24.5).in(up)).why());
        final Lands.Drawn room = (x, y, z) -> y >= 18 || y >= 10 && y < 14 && x >= 4 && x < 44 && z >= 4 && z < 44 && (x != 24 || z < 14 || z >= 35) ? Lands.AIR : Floors.SOLID;
        final Area under = new Area(24.5, 10, 24.5, 40, Double.NaN, 5).on(read(room, 48, 48, 24.5, 24.5, 40));
        assertEquals(Route.Why.NONE, find(room, new Search.Ask(18.5, 10, 24.5, 25, 11.6, 24.5).in(under)).why());
    }

    /** At the foot of a cliff a gallery leads in: as far as the open ground counts as its surface it may go, and it stops two blocks before that. */
    @Test
    void intoACliffItGoesAsFarAsTheOpenGroundReaches() {
        final Lands.Drawn cliff = SearchTest.flat((x, y, z) -> x >= 24 && y >= GROUND && y < GROUND + 16 && (z < 22 || z >= 27 || y >= GROUND + 3 || x >= 44) ? Floors.SOLID : 9);
        final Search.Ask in = new Search.Ask(10.5, GROUND, 24.5, 40.5, GROUND, 24.5);
        assertTrue(find(cliff, in).found());
        final Route r = find(cliff, in.in(new Area(20.5, GROUND, 24.5, 40, 5, Double.NaN).on(read(cliff, 48, 48, 20.5, 24.5, 40))));
        assertEquals(Route.Why.KEPT_IN, r.why());
        final double x = r.legs().get(r.legs().size() - 1).x1();
        assertTrue(x > 25 && x <= 26, "the last height of the open ground is read at 20, 8 blocks from there count, and it stands at " + x);
    }

    /** One that lives beneath leaves the top alone: here where the land over its cave lies low. */
    @Test
    void oneThatLivesBeneathKeepsFromTheTop() {
        final Lands.Drawn cave = (x, y, z) -> {
            if (y >= (z < 12 ? 18 : 40)) return Lands.AIR;
            final boolean room = x >= 4 && x < 44 && z >= 4 && z < 44 && y >= 10 && y < 14;
            return room && (x != 24 || z >= 6 && z < 9 || z >= 38 && z < 41) ? Lands.AIR : Floors.SOLID;
        };
        final Surface own = read(cave, 48, 48, 24.5, 24.5, 40);
        for (final Surface surface : List.of(own, new Surface(24.5, 24.5, 40, own.heights().clone()))) beneath(cave, surface); // read by itself, and as it is saved with it
    }

    private static void beneath(final Lands.Drawn cave, final Surface surface) {
        final Area area = new Area(24.5, 10, 24.5, 40, Double.NaN, 9).on(surface);
        final Search.Ask ask = new Search.Ask(16.5, 10, 22.5, 32.5, 10, 22.5);
        final Route any = find(cave, ask);
        assertTrue(any.found() && any.legs().stream().anyMatch(l -> l.z1() < 12), "the shorter way leads by the door under the valley");
        final Route r = find(cave, ask.in(area));
        assertTrue(r.found() && inside(r, area), r.why().toString());
        assertTrue(r.legs().stream().noneMatch(l -> l.z1() < 18), "it comes nearer than two blocks to where the valley counts");
        final Route to = find(cave, new Search.Ask(16.5, 10, 22.5, 16.5, 10, 6.5).in(area));
        assertEquals(Route.Why.KEPT_IN, to.why());
        final double z = to.legs().get(to.legs().size() - 1).z1();
        assertTrue(z >= 18 && z < 19, "the last height of the valley is read at 8, and it stands at " + z);
    }

    /** Over made-up hills and caverns: no way leads under the floor, and where the shortest stays well above it there is one. */
    @Test
    void overWildLandNoWayLeadsUnderIt() {
        int kept = 0;
        int found = 0;
        for (final Map.Entry<String, IntFunction<Lands.Drawn>> kind : Lands.deep().entrySet()) {
            for (int seed = 1; seed <= 6; seed++) {
                final Lands.Drawn land = kind.getValue().apply(seed);
                final Floors map = Lands.floors(land, Lands.WIDE, 128, Lands.WIDE);
                for (final Body body : List.of(Bodies.leshy(), Bodies.humanoid())) {
                    final Search.Ask ask = WayTrial.between(land, map, body, seed);
                    if (ask == null) continue;
                    final Search free = new Search(map, body, ask);
                    free.work(Integer.MAX_VALUE);
                    if (!free.route().found()) continue;
                    final double x = (ask.x0() + ask.x1()) / 2;
                    final double z = (ask.z0() + ask.z1()) / 2;
                    final Surface surface = read(land, Lands.WIDE, 128, x, z, 90);
                    final double deep = Math.max(1, Math.max(surface.lowest(ask.x0(), ask.z0()) - ask.y0(), surface.lowest(ask.x1(), ask.z1()) - ask.y1()));
                    for (final double more : new double[] {0.5, 3}) {
                        final Area area = new Area(x, (ask.y0() + ask.y1()) / 2, z, 90, deep + more, Double.NaN).on(surface);
                        final Search s = new Search(map, body, ask.in(area));
                        s.work(Integer.MAX_VALUE);
                        final Route r = s.route();
                        final String what = kind.getKey() + " " + seed + " " + body.name + " with " + more + " more";
                        assertTrue(inside(r, area), what + ": it leads under its floor");
                        if (inside(free.route(), area.inside(2.75))) assertTrue(r.found(), what + ": " + r.why());
                        else kept++;
                        if (r.found()) found++;
                    }
                }
            }
        }
        assertTrue(kept > 10 && found > 20, kept + " ways would have led under it and " + found + " were found: too few to show anything");
    }
}
