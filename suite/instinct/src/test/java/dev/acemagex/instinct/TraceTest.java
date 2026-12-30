package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.tool.Bodies;
import dev.acemagex.instinct.tool.Lands;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Body;
import dev.acemagex.instinct.way.Floors;
import dev.acemagex.instinct.way.Leg;
import dev.acemagex.instinct.way.Reaches;
import dev.acemagex.instinct.way.Route;
import dev.acemagex.instinct.way.Scout;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Standing;
import dev.acemagex.instinct.way.Trace;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntFunction;
import org.junit.jupiter.api.Test;

/** What way-finding writes down for somebody who looks on: it is right, and it is written without changing what is found. */
class TraceTest {
    private static final Body MAN = Bodies.humanoid();
    private static final Body LESHY = Bodies.leshy();
    private static final int GROUND = 20;

    /** Lands of whole blocks alone, by which a body one block wide can be checked against each column. */
    private static List<IntFunction<Floors>> whole() {
        final List<IntFunction<Floors>> out = new ArrayList<>();
        out.add(s -> Lands.floors(Lands.trial().get("steep hills").apply(s), 144));
        out.add(s -> Lands.floors(Lands.deep().get("caverns on three floors").apply(s), Lands.WIDE, 96, Lands.WIDE));
        out.add(s -> Lands.floors(Lands.houses(s), Lands.WIDE, 96, Lands.WIDE));
        return out;
    }

    private static Scout scout(final Floors land, final Body body, final Search.Ask ask) {
        return new Scout(new Reaches(land::get, () -> 0), land, body, ask);
    }

    /** Two places that a body can stand on, some way apart, or null where that land has none. */
    private static Search.Ask ask(final Floors land, final Random r) {
        final double[][] ends = new double[2][];
        for (int i = 0; i < 2; i++) {
            for (int tries = 0; ends[i] == null && tries < 200; tries++) {
                final int x = 8 + r.nextInt(Lands.WIDE - 16);
                final int z = 8 + r.nextInt(Lands.WIDE - 16);
                final int[][] at = land.of(x, z);
                if (at.length == 0) continue;
                final int[] one = at[r.nextInt(at.length)];
                if (one[1] >= 80) ends[i] = new double[] {x + 0.5, one[0] / 16.0, z + 0.5};
            }
            if (ends[i] == null) return null;
        }
        return new Search.Ask(ends[0][0], ends[0][1], ends[0][2], ends[1][0], ends[1][1], ends[1][2], 0.75, null, null, 6000);
    }

    /** The control to that is a planted fault that lets a search go by its notes. */
    @Test
    void aSearchFindsTheSameWhetherItNotesWhatItDoesOrNot() {
        int long0 = 0;
        int straight = 0;
        for (final IntFunction<Floors> lands : whole()) {
            for (int seed = 1; seed <= 2; seed++) {
                final Floors land = lands.apply(seed);
                final Random r = new Random(seed);
                for (int n = 0; n < 8; n++) {
                    final Search.Ask ask = ask(land, r);
                    if (ask == null) continue;
                    final Body body = n % 2 == 0 ? MAN : LESHY;
                    final Scout alone = scout(land, body, ask);
                    final Scout seen = scout(land, body, ask);
                    final Trace t = new Trace(ask, body);
                    seen.notes(t);
                    Search.Now now;
                    do {
                        now = alone.work(50);
                        assertEquals(now, seen.work(50));
                        assertEquals(alone.looked(), seen.looked());
                    } while (now != Search.Now.DONE);
                    assertEquals(alone.route(), seen.route());
                    if (t.count() == 0) {
                        straight++;
                        assertTrue(alone.looked() <= 1, "it noted nothing of " + alone.looked() + " places");
                        continue;
                    }
                    assertEquals(Math.ceilDiv(alone.looked(), t.step()), t.count(), "places noted");
                    if (t.step() > 1) long0++;
                }
            }
        }
        assertTrue(long0 > 0, "no search was so long that its notes were thinned");
        assertTrue(straight < 40, "nearly all went straight there");
    }

    /** Each place noted is one that it can stand on there: so east is east, and up is up. */
    @Test
    void whatItNotesIsWhereItLooked() {
        int seen = 0;
        for (final IntFunction<Floors> lands : whole()) {
            final Floors land = lands.apply(3);
            final Random r = new Random(4);
            for (int n = 0; n < 5; n++) {
                final Search.Ask ask = ask(land, r);
                if (ask == null) continue;
                final Scout s = scout(land, MAN, ask);
                final Trace t = new Trace(ask, MAN);
                s.notes(t);
                s.work(Integer.MAX_VALUE);
                final int[] at = t.first(t.count());
                for (final int p : at) {
                    final int x = t.x + Trace.alongX(p);
                    final int z = t.z + Trace.alongZ(p);
                    final double y = t.y / 16.0 + Trace.up(p);
                    assertTrue(Arrays.stream(land.of(x, z)).anyMatch(f -> f[0] == Math.round(y * 16) && f[1] >= 32), "nobody stands at " + x + " " + y + " " + z);
                }
                if (at.length == 0) continue;
                seen += at.length;
                assertTrue(Math.abs(Trace.alongX(at[0])) + Math.abs(Trace.alongZ(at[0])) <= 1, "it did not begin where it was");
                if (!s.route().found() || t.step() > 1) continue;
                final int last = at[at.length - 1]; // the order is kept: the last it looks at is there
                assertTrue(Math.hypot(t.x + Trace.alongX(last) + 0.5 - ask.x1(), t.z + Trace.alongZ(last) + 0.5 - ask.z1()) <= ask.near() + 1e-6, "the last is not at its goal");
            }
        }
        assertTrue(seen > 1000, "only " + seen + " places were looked at");
    }

    @Test
    void aLongSearchIsKeptWholeButThinner() {
        // shut in with a goal outside: it looks at everything there is
        final Floors land = Lands.floors((x, y, z) -> y < GROUND || x < 1 || z < 1 || x > 94 || z > 94 ? Floors.SOLID : Lands.AIR, 160, 48, 96);
        final Search.Ask ask = new Search.Ask(48.5, GROUND, 48.5, 150.5, GROUND, 48.5);
        final Scout s = scout(land, MAN, ask);
        final Trace t = new Trace(ask, MAN);
        s.notes(t);
        int[] before = null;
        int halved = 0;
        while (s.work(1) != Search.Now.DONE) {
            assertTrue(t.count() <= Trace.MOST);
            if (t.count() == Trace.MOST && before == null) before = t.first(Trace.MOST);
            if (before == null || t.count() == Trace.MOST) continue;
            final int[] half = new int[Trace.MOST / 2];
            for (int i = 0; i < half.length; i++) half[i] = before[i * 2];
            assertArrayEquals(half, t.first(half.length), "not every second of them was kept");
            before = null;
            halved++;
        }
        assertEquals(2, halved);
        assertEquals(4, t.step());
        assertTrue(s.looked() > 8000, "it looked at only " + s.looked());
        assertEquals(Math.ceilDiv(s.looked(), 4), t.count());
    }

    @Test
    void itSaysWhereABodyCanStand() {
        for (final IntFunction<Floors> lands : whole()) {
            final Floors land = lands.apply(5);
            final Random r = new Random(6);
            for (int n = 0; n < 6; n++) {
                final Search.Ask ask = ask(land, r);
                if (ask == null) continue;
                final int x = (int) Math.floor(ask.x0());
                final int y = (int) Math.round(ask.y0() * 16);
                final int z = (int) Math.floor(ask.z0());
                final Set<List<Double>> real = new HashSet<>();
                for (int dx = -7; dx <= 7; dx++) {
                    for (int dz = -7; dz <= 7; dz++) for (final int[] f : land.of(x + dx, z + dz)) if (f[1] >= 32 && Math.abs(f[0] - y) <= 5 * 16) real.add(List.of((double) dx, (f[0] - y) / 16.0, (double) dz));
                }
                final Standing is = Standing.about(land, MAN, null, x, y, z, 7, 5, 100_000);
                assertEquals(real, places(is.stands()));
                assertEquals(real.size(), is.stands().length, "a place twice");
                assertEquals(0, is.out().length);
                // two wide it stands on corners, and a search that begins there has ground under it
                final Standing wide = Standing.about(land, LESHY, null, x, y, z, 5, 4, 100_000);
                for (int i = 0; i < wide.stands().length; i += 7) {
                    final int p = wide.stands()[i];
                    final Scout s = scout(land, LESHY, new Search.Ask(x + Trace.alongX(p), y / 16.0 + Trace.up(p), z + Trace.alongZ(p), ask.x1(), ask.y1(), ask.z1(), 0.75, null, null, 5));
                    s.work(Integer.MAX_VALUE);
                    assertTrue(s.route().why() != Route.Why.ADRIFT, "it cannot stand there");
                }
            }
        }
    }

    private static Set<List<Double>> places(final int[] of) {
        final Set<List<Double>> out = new HashSet<>();
        for (final int p : of) out.add(List.of((double) Trace.alongX(p), Trace.up(p), (double) Trace.alongZ(p)));
        return out;
    }

    @Test
    void whereItsAreaForbidsItIsToldApartAndTheFarthestAreLeftOut() {
        final Floors land = SearchTest.map(SearchTest.flat((x, y, z) -> 9));
        final Area area = new Area(20.5, GROUND, 24.5, 8, Double.NaN, Double.NaN);
        final Standing is = Standing.about(land, MAN, area, 24, GROUND * 16, 24, 9, 4, 1000);
        assertEquals(19 * 19, is.stands().length + is.out().length);
        for (final int p : is.stands()) assertTrue(Math.hypot(24 + Trace.alongX(p) - 20, Trace.alongZ(p)) <= 6, "it may not go there");
        for (final int p : is.out()) assertTrue(Math.hypot(24 + Trace.alongX(p) - 20, Trace.alongZ(p)) > 6, "it may go there");
        final Standing few = Standing.about(land, MAN, area, 24, GROUND * 16, 24, 9, 4, 25);
        assertEquals(25, few.stands().length + few.out().length);
        for (final int[] l : List.of(few.stands(), few.out())) for (final int p : l) assertTrue(Math.max(Math.abs(Trace.alongX(p)), Math.abs(Trace.alongZ(p))) <= 2, "a far one came before a near one");
        // what it was not given it doesn't know, and nobody gets it for that
        final Floors empty = new Floors(0, 0, 0, 3, 3, 3);
        assertEquals(0, Standing.about(empty, MAN, null, 24, GROUND * 16, 24, 9, 4, 1000).stands().length);
        for (int i = 0; i < 27; i++) assertNull(empty.get(i % 3, i / 3 % 3, i / 9));
    }

    /** A search is given no more of the land than it asks for, so at some heights the sky within reach of the view is in a cube that nobody asked for. */
    @Test
    void whatASearchCameToKnowIsEnoughAtEveryHeight() {
        for (int ground = 17; ground <= 33; ground++) {
            final int g = ground;
            final Floors land = Lands.floors((x, y, z) -> y < g || x == 26 && y < g + 4 && z > 17 ? Floors.SOLID : Lands.AIR, 48, 64, 48);
            final Floors map = new Floors(0, 0, 0, 3, 4, 3);
            final Search.Ask ask = new Search.Ask(24.5, g, 24.5, 29.5, g, 24.5);
            final Scout s = new Scout(new Reaches(land::get, () -> 0), map, MAN, ask);
            for (Search.Now now = s.work(50); now != Search.Now.DONE; now = s.work(50)) {
                if (now != Search.Now.WANTS) continue;
                final int[] c = s.wants();
                map.set(c[0], c[1], c[2], land.get(c[0], c[1], c[2]));
            }
            assertTrue(s.route().found());
            final int[] stands = Standing.about(map, MAN, null, 24, g * 16, 24, 5, 6, 1000).stands();
            assertEquals(110, Arrays.stream(stands).filter(p -> Trace.up(p) == 0).count(), "at the height of " + g); // all but where the wall is
        }
    }

    /** Beside a drop a wide body's box hangs over land that nobody asked for: it stands on the edge all the same. */
    @Test
    void theEdgeOfADropIsToldThoughWhatLiesBelowIsNotKnown() {
        for (int ground = 33; ground <= 38; ground++) {
            final int g = ground;
            final Floors land = Lands.floors((x, y, z) -> y < (x < 26 ? g : 5) ? Floors.SOLID : Lands.AIR, 48, 64, 48);
            final Floors map = new Floors(0, 0, 0, 3, 4, 3);
            for (int i = 0; i < 18; i++) map.set(i % 3, 2 + i / 9, i / 3 % 3, land.get(i % 3, 2 + i / 9, i / 3 % 3));
            final int[] stands = Standing.about(map, LESHY, null, 24, g * 16, 24, 5, 6, 1000).stands();
            assertArrayEquals(Standing.about(land, LESHY, null, 24, g * 16, 24, 5, 6, 1000).stands(), stands, "at the height of " + g);
            assertTrue(Arrays.stream(stands).anyMatch(p -> Trace.alongX(p) == 2), "nobody stands on the edge");
        }
    }

    /** A line through its points keeps by the ground, and flat ground needs no more than two. */
    @Test
    void aLegIsDrawnAlongItsGround() {
        int bent = 0;
        for (final String name : Lands.trial().keySet()) {
            final Floors land = Lands.floors(Lands.trial().get(name).apply(2), 144);
            final Random r = new Random(9);
            for (int n = 0; n < 6; n++) {
                final Search.Ask ask = ask(land, r);
                final Scout s = scout(land, MAN, ask);
                s.work(Integer.MAX_VALUE);
                for (final Leg l : s.route().legs()) {
                    final List<double[]> p = l.points(0.6);
                    assertArrayEquals(new double[] {l.x0(), l.y0(), l.z0()}, p.get(0));
                    assertArrayEquals(new double[] {l.x1(), l.y1(), l.z1()}, p.get(p.size() - 1));
                    assertTrue(p.size() <= l.under().length, "more points than looks at the ground");
                    if (p.size() > 2) bent++;
                    for (int i = 0; i < l.under().length; i++) {
                        final double at = l.far() * i / (l.under().length - 1);
                        final double off = Math.abs(line(l, p, at) - l.under()[i] / 16.0);
                        assertTrue(off <= 0.6 + 1e-6, name + ": the line is " + off + " from the ground at " + at + " of " + l);
                    }
                }
            }
        }
        assertTrue(bent > 10, "only " + bent + " legs went over ground that is no line");
    }

    /** How high a line through those points is so many blocks along a leg. */
    private static double line(final Leg l, final List<double[]> p, final double at) {
        for (int i = 1; i < p.size(); i++) {
            final double a = Math.hypot(p.get(i - 1)[0] - l.x0(), p.get(i - 1)[2] - l.z0());
            final double b = Math.hypot(p.get(i)[0] - l.x0(), p.get(i)[2] - l.z0());
            if (at <= b + 1e-9) return b - a < 1e-9 ? p.get(i)[1] : p.get(i - 1)[1] + (p.get(i)[1] - p.get(i - 1)[1]) * (at - a) / (b - a);
        }
        return p.get(p.size() - 1)[1];
    }
}
