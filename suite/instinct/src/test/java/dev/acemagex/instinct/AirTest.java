package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.way.Air;
import dev.acemagex.instinct.way.AirRoute;
import dev.acemagex.instinct.way.AirSearch;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Soar;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Flying over small drawn lands: what is free, the way that is found, and that a body taken along it touches nothing on any tick. */
class AirTest {
    private static final int SIZE = 48;
    private static final int GROUND = 16;
    private static final double WIDE = 0.8;
    private static final double PACE = 0.3;
    private static final double UP = 0.1;
    private static final int MOST = 4000;

    /** Flat ground, and over it what {@code more} says. */
    private static Floors land(final Lands.Drawn more) {
        return Lands.floors((x, y, z) -> y < GROUND ? Floors.SOLID : more.at(x, y, z), SIZE, SIZE, SIZE);
    }

    private static final Lands.Drawn OPEN = (x, y, z) -> Lands.AIR;

    private static Soar.Goal goal(final double x, final double y, final double z, final Area area) {
        return new Soar.Goal(x, y, z, 1, 0, false, area);
    }

    private static AirSearch search(final Floors map, final double x, final double y, final double z, final Soar.Goal g) {
        return new AirSearch(map, WIDE, WIDE, new AirSearch.Ask(x, y, z, g.x(), g.y(), g.z(), g.near(), g.over(), g.settles(), PACE, UP, UP, 1.5, MOST, g.area()));
    }

    private static AirRoute find(final Floors map, final double x, final double y, final double z, final Soar.Goal g) {
        final AirSearch s = search(map, x, y, z, g);
        assertEquals(Search.Now.DONE, s.work(Integer.MAX_VALUE));
        return s.route();
    }

    /** One that flies over a land. A look is done in the tick after it began. */
    private static final class Bird {
        final Floors map;
        final Air air;
        double x;
        double y;
        double z;
        double top;
        int ticks;
        int looks;
        final Soar soar;

        Bird(final Floors map, final double x, final double y, final double z) {
            this.map = map;
            this.air = new Air(map, WIDE, WIDE);
            this.x = x;
            this.y = y;
            this.z = z;
            this.top = y;
            this.soar = new Soar(new Soar.Wings(2, UP, UP, 0.02, 1.5, MOST), ask -> {
                looks++;
                final AirSearch s = new AirSearch(map, WIDE, WIDE, ask);
                return new Soar.Look() {
                    @Override
                    public boolean done() {
                        return s.work(Integer.MAX_VALUE) == Search.Now.DONE;
                    }

                    @Override
                    public AirRoute route() {
                        return s.route();
                    }

                    @Override
                    public Floors land() {
                        return map;
                    }

                    @Override
                    public void give(final int... cube) {
                        throw new AssertionError("all cubes are there");
                    }

                    @Override
                    public void renew() {
                    }

                    @Override
                    public void stop() {
                    }
                };
            });
        }

        void tick(final Soar.Goal to) {
            soar.tick(x, y, z, WIDE, WIDE, PACE, PACE, to);
            assertTrue(Math.hypot(soar.x(), soar.z()) <= PACE + 1e-9 && Math.abs(soar.y()) <= UP + 1e-9, () -> "too fast: " + soar.x() + " " + soar.y() + " " + soar.z());
            // as the game does: up or down first, then along the longer side, then the shorter
            final boolean zFirst = Math.abs(soar.x()) < Math.abs(soar.z());
            goes(0, moves(soar.y()), 0);
            goes(zFirst ? 0 : moves(soar.x()), 0, zFirst ? moves(soar.z()) : 0);
            goes(zFirst ? moves(soar.x()) : 0, 0, zFirst ? 0 : moves(soar.z()));
            top = Math.max(top, y);
            ticks++;
            if (to.area() != null) assertTrue(to.area().holds(x, y, z), () -> "out of its area at " + x + " " + y + " " + z);
        }

        private void goes(final double dx, final double dy, final double dz) {
            assertEquals(Air.Is.FREE, air.line(x, y, z, x + dx, y + dy, z + dz, false), () -> "it touches something from " + x + " " + y + " " + z + " by " + dx + " " + dy + " " + dz + " in tick " + ticks);
            x += dx;
            y += dy;
            z += dz;
        }

        /** The game takes so little for none. */
        private static double moves(final double by) {
            return Math.abs(by) < 0.003 ? 0 : by;
        }

        /** Goes until it says that it is there, or that no way leads there. */
        Soar.Now goes(final Soar.Goal to) {
            for (int i = 0; i < 2000; i++) {
                tick(to);
                if (soar.now() == Soar.Now.ARRIVED || soar.now() == Soar.Now.NO_WAY) return soar.now();
            }
            throw new AssertionError("still " + soar.now() + " at " + x + " " + y + " " + z);
        }

        double off(final Soar.Goal to) {
            return Math.sqrt((to.x() - x) * (to.x() - x) + (to.y() - y) * (to.y() - y) + (to.z() - z) * (to.z() - z));
        }
    }

    @Test
    void straight() {
        final Bird b = new Bird(land(OPEN), 8.3, 20, 24.1);
        final Soar.Goal to = goal(40.7, 23, 20.2, null);
        assertEquals(Soar.Now.ARRIVED, b.goes(to));
        assertEquals(1, b.soar.route().points().size());
        assertEquals(0, b.soar.route().looked());
        assertTrue(b.off(to) <= 1);
        assertEquals(1, b.looks);
    }

    /** The whole box, not its middle: beside a post, under a fence that stands half a block out of its cube, and past a corner that only the box touches. */
    @Test
    void boxes() {
        final Air air = new Air(land((x, y, z) -> x == 20 && z == 20 && y == 31 ? Lands.POST : Lands.AIR), WIDE, WIDE);
        assertEquals(Air.Is.FULL, air.line(10, 31.5, 20.5, 30, 31.5, 20.5, false));
        assertEquals(Air.Is.FULL, air.line(10, 32.4, 20.5, 30, 32.4, 20.5, false), "the post is a block and a half high");
        assertEquals(Air.Is.FREE, air.line(10, 32.5, 20.5, 30, 32.5, 20.5, false));
        assertEquals(Air.Is.FULL, air.line(10, 31, 21, 30, 31, 21, false), "0.4 aside of its middle, and the post begins 0.375 aside");
        assertEquals(Air.Is.FREE, air.line(10, 31, 21.03, 30, 31, 21.03, false));
        assertEquals(Air.Is.FULL, air.line(18, 31, 23.4, 23.4, 31, 18, false), "slanting past it, with a corner of the box over it");
        assertEquals(Air.Is.END, air.line(10, 40, 20, 60, 40, 20, false));
    }

    @Test
    void overAWall() {
        final Bird b = new Bird(land((x, y, z) -> x >= 22 && x < 26 && y < 34 ? Floors.SOLID : Lands.AIR), 10.5, 18, 24.5);
        final Soar.Goal to = goal(38.5, 18, 24.5, null);
        assertEquals(Soar.Now.ARRIVED, b.goes(to));
        assertTrue(b.off(to) <= 1);
        assertTrue(b.top >= 34 && b.top < 36, "it went " + b.top + " high over a wall of 34");
    }

    @Test
    void throughAGap() {
        final Bird b = new Bird(land((x, y, z) -> x >= 22 && x < 26 && !(y == 22 && z == 18) ? Floors.SOLID : Lands.AIR), 10.5, 18, 24.5);
        final Soar.Goal to = goal(38.5, 18, 24.5, null);
        assertEquals(Soar.Now.ARRIVED, b.goes(to));
        assertTrue(b.off(to) <= 1);
    }

    @Test
    void upAShaft() {
        final Floors map = land((x, y, z) -> y >= 20 && y < 40 && !(x == 30 && z == 12) ? Floors.SOLID : Lands.AIR);
        final Bird b = new Bird(map, 10.5, 17, 24.5);
        final Soar.Goal to = goal(12.5, 42, 24.5, null);
        assertEquals(Soar.Now.ARRIVED, b.goes(to));
        assertTrue(b.off(to) <= 1);
        // one that is wider than the shaft finds none
        final AirSearch wider = new AirSearch(map, 1.2, WIDE, new AirSearch.Ask(10.5, 17, 24.5, 12.5, 42, 24.5, 1, 0, false, PACE, UP, UP, 1.5, 100000, null));
        assertEquals(Search.Now.DONE, wider.work(Integer.MAX_VALUE));
        assertFalse(wider.route().found());
    }

    /** What harms and water are walls: round each of them, with a gap that leads through beside it. */
    @Test
    void roundWhatHarms() {
        for (final int what : new int[] {Floors.HARM, Floors.WATER}) {
            final Floors map = land((x, y, z) -> x >= 22 && x < 26 && z > 12 ? what : Lands.AIR);
            assertEquals(Air.Is.FULL, new Air(map, WIDE, WIDE).line(10.5, 18, 24.5, 38.5, 18, 24.5, false));
            final Bird b = new Bird(map, 10.5, 18, 24.5);
            final Soar.Goal to = goal(38.5, 18, 24.5, null);
            assertEquals(Soar.Now.ARRIVED, b.goes(to));
            assertTrue(b.off(to) <= 1);
        }
    }

    /** No way out of a closed room, nor into one: it goes to the nearest place, and looks more and more seldom. */
    @Test
    void closedRoom() {
        final Floors map = land((x, y, z) -> x >= 18 && x <= 30 && z >= 18 && z <= 30 && y <= 28 && (x == 18 || x == 30 || z == 18 || z == 30 || y == 28) ? Floors.SOLID : Lands.AIR);
        final Bird in = new Bird(map, 20.5, 18, 24.5);
        final Soar.Goal outside = goal(40.5, 18, 24.5, null);
        assertEquals(Soar.Now.NO_WAY, in.goes(outside));
        assertEquals(Route.Why.WALLED_IN, in.soar.route().why());
        assertEquals(29.5, in.x, 0.02, "the nearest place is at the wall");
        final int looks = in.looks;
        for (int i = 0; i < 600; i++) in.tick(outside);
        assertTrue(in.looks - looks >= 3 && in.looks - looks <= 6, "it looked " + (in.looks - looks) + " times in 600 ticks");
        assertEquals(Soar.Now.NO_WAY, in.soar.now());

        final AirRoute r = find(map, 6.5, 18, 24.5, goal(24.5, 18, 24.5, null));
        assertFalse(r.found());
        assertTrue(r.looked() <= MOST);
        final double[] end = r.points().get(r.points().size() - 1);
        assertTrue(Math.hypot(end[0] - 24.5, end[2] - 24.5) < 8, "it ends at " + end[0] + " " + end[1] + " " + end[2]);
    }

    /** The only way round leads out of its area: it finds none, and every bit of what it finds is inside; and to a goal outside it comes to the edge. */
    @Test
    void keepsToItsArea() {
        final Floors map = land((x, y, z) -> x >= 22 && x < 26 && z > 7 ? Floors.SOLID : Lands.AIR);
        final Area area = new Area(24, 20, 24, 12, Double.NaN, Double.NEGATIVE_INFINITY);
        final Soar.Goal over = goal(34.5, 18, 24.5, area);
        assertTrue(find(map, 14.5, 18, 24.5, goal(34.5, 18, 24.5, null)).found());
        final Bird b = new Bird(map, 14.5, 18, 24.5);
        assertEquals(Soar.Now.NO_WAY, b.goes(over));
        assertEquals(Route.Why.KEPT_IN, b.soar.route().why());

        final Bird free = new Bird(land(OPEN), 14.5, 18, 24.5);
        assertEquals(Soar.Now.NO_WAY, free.goes(goal(46, 18, 24.5, area)));
        assertEquals(Route.Why.KEPT_IN, free.soar.route().why());
        assertTrue(free.x > 33, "it stopped at " + free.x + ", and the edge lies near 36");
    }

    /** One that is outside comes in, and goes no farther out on the way. */
    @Test
    void comesHome() {
        final Area area = new Area(12, 20, 24, 8, Double.NaN, Double.NEGATIVE_INFINITY);
        final AirRoute r = find(land((x, y, z) -> x == 28 && y < 26 ? Floors.SOLID : Lands.AIR), 40.5, 27, 24.5, goal(12, 20, 24, area));
        assertTrue(r.found(), () -> r.why().toString());
        final double[] end = r.points().get(r.points().size() - 1);
        assertTrue(area.holds(end[0], end[1], end[2]));
    }

    /** It asks for a cube only where it looks, goes on once it has it, and takes land that is not loaded for the end. */
    @Test
    void missingLand() {
        final Floors all = land(OPEN);
        final Floors map = new Floors(0, 0, 0, 3, 3, 3);
        final AirSearch s = search(map, 8.5, 20, 24.5, goal(40.5, 20, 24.5, null));
        final List<String> asked = new ArrayList<>();
        while (s.work(10) == Search.Now.WANTS) {
            final int[] c = s.wants();
            asked.add(c[0] + " " + c[1] + " " + c[2]);
            map.set(c[0], c[1], c[2], all.get(c[0], c[1], c[2]));
        }
        assertTrue(s.route().found());
        assertEquals(3, asked.size(), asked::toString);

        final Floors cut = land(OPEN);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) cut.set(2, y, z, Floors.Cube.GONE);
        final AirRoute r = find(cut, 8.5, 20, 24.5, goal(40.5, 20, 24.5, null));
        assertEquals(Route.Why.NOT_LOADED, r.why());
        for (final double[] p : r.points()) assertTrue(p[0] + WIDE / 2 <= 32);
        assertTrue(r.points().get(r.points().size() - 1)[0] > 30);
    }

    /** A goal lies so far over ground or water, no higher than there is room, and one in the air stays where it is unless it is to settle. */
    @Test
    void height() {
        final Floors map = land((x, y, z) -> x > 30 && y < 20 ? Floors.WATER : x < 12 && y == 18 ? Floors.SOLID : Lands.AIR);
        assertEquals(18, over(map, 20.5, 16, false), 1e-6);
        assertEquals(22, over(map, 40.5, 20, false), 1e-6);
        assertEquals(17.2, over(map, 6.5, 16, false), 1e-6, "under a roof at 18");
        assertEquals(30, over(map, 20.5, 30, false), 1e-6);
        assertEquals(18, over(map, 20.5, 30, true), 1e-6);
        assertEquals(22, over(map, 40.5, 17, true), 1e-6, "from in the water up over it");
    }

    private static double over(final Floors map, final double x, final double y, final boolean settles) {
        return find(map, 24.5, 24, 24.5, new Soar.Goal(x, y, 24.5, 1, 2, settles, null)).y();
    }

    /** One that is in water, or in what harms, goes the short way out of it, and then its way. */
    @Test
    void outOfWater() {
        final Floors map = land((x, y, z) -> x < 24 && y < 20 ? Floors.WATER : Lands.AIR);
        final AirRoute r = find(map, 10.5, 17, 24.5, goal(38.5, 22, 24.5, null));
        assertTrue(r.found() && r.out());
        assertEquals(20, r.points().get(0)[1], 1e-6);
        assertEquals(10.5, r.points().get(0)[0], 1e-6);
        final Floors walled = Lands.floors((x, y, z) -> Floors.SOLID, SIZE, SIZE, SIZE);
        assertEquals(Route.Why.ADRIFT, find(walled, 10.5, 17, 24.5, goal(38.5, 22, 24.5, null)).why());
    }

    /** It goes after a goal that moves, and is content while that stays near. */
    @Test
    void goalThatMoves() {
        final Bird b = new Bird(land((x, y, z) -> x == 24 && y < 24 ? Floors.SOLID : Lands.AIR), 10.5, 18, 10.5);
        Soar.Goal to = null;
        for (int i = 0; i < 400; i++) {
            to = goal(12.5 + i * 0.05, 18, 10.5 + i * 0.05, null);
            b.tick(to);
        }
        assertEquals(Soar.Now.ARRIVED, b.goes(to));
        assertTrue(b.off(to) <= 2);
        final int looks = b.looks;
        for (int i = 0; i < 100; i++) b.tick(to);
        assertEquals(looks, b.looks);
        assertNotNull(b.soar.route());
    }

    /** The way that it is on is walled up before it: it looks anew before it comes to that. */
    @Test
    void landThatChanges() {
        final Floors map = land(OPEN);
        final Bird b = new Bird(map, 8.5, 18, 24.5);
        final Soar.Goal to = goal(40.5, 18, 24.5, null);
        for (int i = 0; i < 30; i++) b.tick(to);
        final Floors other = land((x, y, z) -> x == 24 && y < 24 ? Floors.SOLID : Lands.AIR);
        for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) map.set(1, y, z, other.get(1, y, z));
        assertEquals(Soar.Now.ARRIVED, b.goes(to));
        assertTrue(b.top >= 24);
        assertEquals(2, b.looks);
    }
}
