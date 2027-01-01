package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Board.Part;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BoardTest {

    private static final Vec3 ENTRY = new Vec3(0.5, 102.62, 4.5);

    private static Board before(final Vec3 eye, final boolean map) {
        return Board.before(Stand.LEFT.facing(eye), eye, map);
    }

    private static Board.Spot at(final Board b, final Vec3 eye, final double right, final double up) {
        return b.spot(eye, b.stand().point(right, up, b.out()).subtract(eye).normalize());
    }

    @Test
    void eachPartIsHitWhereItIs() {
        for (final boolean map : new boolean[] {true, false}) {
            final Board b = before(ENTRY, map);
            for (final Part p : Part.values()) {
                if (!b.has(p)) continue;
                for (final double k : new double[] {-0.95, 0, 0.95}) {
                    final Board.Spot s = at(b, ENTRY, b.right(p) + k * p.wide * b.size(), b.up(p) + k * p.high * b.size());
                    assertNotNull(s, p + " " + map);
                    assertSame(p, s.part(), p + " at " + k + ", map " + map);
                    assertEquals(k, s.right(), 1e-6);
                    assertEquals(k, s.up(), 1e-6);
                }
            }
        }
        final Board alone = before(ENTRY, false), whole = before(ENTRY, true);
        assertNull(at(alone, ENTRY, 0.1 * alone.size(), -0.34 * alone.size()).part(), "beside its parts, and still the menu");
        assertNull(at(whole, ENTRY, 0.85 * whole.size(), 0), "beside it all");
        assertNull(at(whole, ENTRY, 0, whole.size()), "over it");
    }

    @Test
    void noPartLiesOverAnother() {
        for (final boolean map : new boolean[] {true, false}) {
            final Board b = before(ENTRY, map);
            for (final Part p : Part.values()) for (final Part q : Part.values()) {
                if (p == q || !b.has(p) || !b.has(q)) continue;
                assertTrue(Math.abs(b.right(p) - b.right(q)) >= (p.wide + q.wide) * b.size() - 1e-9 || Math.abs(b.up(p) - b.up(q)) >= (p.high + q.high) * b.size() - 1e-9, p + " over " + q + ", map " + map);
            }
        }
    }

    /** From every place in the room where somebody can have the wheel open before them. The wall is the plane z = 0. */
    @Test
    void itStandsBeforeTheReaderOutOfTheWallAndBesideTheDoor() {
        int near = 0;
        for (double x = -3.7; x <= 4.7; x += 0.2) {
            for (double z = 0.3; z <= 9.7; z += 0.2) {
                final Vec3 eye = new Vec3(x, 102.62, z);
                if (eye.subtract(Stand.LEFT.middle()).horizontalDistance() < Feel.INSIDE) continue;
                for (final Board b : new Board[] {before(eye, true), before(eye, false)}) {
                    assertTrue(b.out() > 0 && b.out() <= Feel.BUTTON_OUT);
                    if (b.out() < Feel.BUTTON_OUT) near++;
                    for (final int side : new int[] {-1, 1}) {
                        for (final Part p : Part.values()) {
                            if (!b.has(p)) continue;
                            final Vec3 edge = b.stand().point(b.right(p) + side * p.wide * b.size(), b.up(p), b.out());
                            assertTrue(edge.z > 0, p + " in the wall, read from " + eye);
                            assertTrue(Math.abs(Doorway.CASTLE.place(edge).right()) > Doorway.CASTLE.wide() / 2, p + " in the way through, read from " + eye);
                        }
                    }
                }
            }
        }
        assertTrue(near > 50, near + " places near by");
    }

    /** Across the room it fills the place the wheel had, and close by all of it is in view. */
    @Test
    void itGrowsWithTheWayToIt() {
        final double wheel = 2 * Feel.ARROW_UP;
        final Vec3 close = Stand.LEFT.middle().add(0, 1.02, 2);
        for (final boolean map : new boolean[] {true, false}) {
            final Board across = before(ENTRY, map);
            assertEquals(1.35, across.size(), 1e-9);
            assertEquals(map ? 1 : 1.2, before(close, map).size(), 1e-9);
            assertEquals(1.35, across.withoutMap().size(), 1e-9);
            final double high = across.up(Part.NAME) - across.up(Part.MAKE) + (Part.NAME.high + Part.MAKE.high) * across.size();
            assertTrue(high > (map ? 0.9 : 0.5) * wheel && high < 1.1 * wheel, high + " of " + wheel + ", map " + map);
        }
        final Board b = before(close, true);
        final Stand.Ray ray = b.stand().ray(close, Vec3.ZERO);
        final double far = ray.o() - b.out(), y = ray.up(0);
        final double top = Math.atan((b.up(Part.NAME) + Part.NAME.high - y) / far), bottom = Math.atan((b.up(Part.MAKE) - Part.MAKE.high - y) / far);
        assertTrue(Math.toDegrees(top - bottom) < 70, Math.toDegrees(top - bottom) + " degrees");
    }

    @Test
    void theHandGoesOnBeyondTheMapsEdge() {
        final Board b = before(ENTRY, true);
        final Vec3 beside = b.stand().point(b.right(Part.MAP) + 1.5 * Part.MAP.wide * b.size(), b.up(Part.MAP), b.out());
        final Board.Spot s = b.on(Part.MAP, ENTRY, beside.subtract(ENTRY).normalize());
        assertEquals(1.5, s.right(), 1e-6);
        assertEquals(0, s.up(), 1e-6);
        assertNull(b.on(Part.MAP, ENTRY, ENTRY.subtract(beside).normalize()), "the eye has turned away");
    }
}
