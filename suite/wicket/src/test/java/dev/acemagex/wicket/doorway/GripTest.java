package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GripTest {

    /** Where people stand before a wheel, seen as it faces them: to the right, up, and out from its axis. */
    private static final double[][] EYES = {{0, 0, 3}, {0, 0, 4.9}, {0, 0.02, 9}, {0.7, 0, 2.4}, {-1.5, 0.5, 3}, {0, -0.1, 1.6}};

    private final Stand stand = Stand.LEFT.facing(new Vec3(-0.9, 102.62, 3.3));
    private final Wheel wheel = new Wheel(9, 4);

    private Vec3 at(final double right, final double up, final double out) {
        return stand.point(right, up, out);
    }

    /** A look at a point, and then so many degrees higher. */
    private static Vec3 look(final Vec3 eye, final Vec3 at, final double higher) {
        final Vec3 to = at.subtract(eye);
        final double up = Math.atan2(to.y, to.horizontalDistance()) + Math.toRadians(higher), flat = Math.cos(up) / to.horizontalDistance();
        return new Vec3(to.x * flat, Math.sin(up), to.z * flat);
    }

    private Grip take(final Vec3 eye, final Vec3 look) {
        wheel.grab();
        return new Grip(stand, stand.wheel(eye, look, wheel, false), eye, look);
    }

    private void go(final double by) {
        assertFalse(Double.isNaN(by), "still in the hand");
        wheel.pull(by);
        wheel.step(0.01);
    }

    /** So many degrees the look goes by what was at this height on this place's picture, seen from the side. */
    private double off(final Vec3 eye, final Vec3 look, final long place, final double along) {
        final double a = Stand.angle(wheel, place), lean = Math.toRadians(a);
        final Vec3 to = at(0, Stand.up(a) + along * Math.cos(lean), Stand.out(a) + along * Math.sin(lean)).subtract(eye), ahead = Doorway.ahead(stand.yaw());
        return Math.toDegrees(Math.atan2(look.y, look.dot(ahead)) - Math.atan2(to.y, to.dot(ahead)));
    }

    /** The point is one of a flat picture, a little farther out than the rim, and it is found by its own place on it. */
    @Test
    void whatIsHeldStaysUnderTheLook() {
        for (final double[] e : EYES) {
            for (final double along : new double[] {0, 0.12, -0.2}) {
                final Vec3 eye = at(e[0], e[1], e[2]);
                wheel.set(9, 4);
                final long place = wheel.place();
                final Vec3 middle = at(0, along, Feel.RADIUS);
                final Grip g = take(eye, look(eye, middle, 0));
                for (final double most : new double[] {4, -4}) {
                    for (int i = 0; i <= 40; i++) {
                        final Vec3 look = look(eye, middle, most * Math.sin(Math.PI * i / 40));
                        go(g.pull(eye, look));
                        assertEquals(0, off(eye, look, place, along), 1e-6, "from " + e[2] + ", held at " + along);
                    }
                }
                wheel.letGo();
            }
        }
    }

    @Test
    void alsoWhileTheyWalk() {
        final Vec3 held = at(0, 0, Feel.RADIUS);
        Vec3 eye = at(0, 0, 4);
        final Grip g = take(eye, look(eye, held, 0));
        final Vec3 look = look(eye, held, 3);
        for (int i = 0; i <= 50; i++) {
            eye = at(0.01 * i, 0, 4 - 0.03 * i);
            go(g.pull(eye, look));
            assertEquals(0, off(eye, look, 4, 0), 1e-6);
        }
        assertTrue(Math.abs(wheel.at() - 4) > 0.05, "it did turn meanwhile");
    }

    /** From its middle over its end and beyond, in steps of a twentieth of a degree. */
    @Test
    void upBringsTheLaterOnesEverOnWithoutAJerk() {
        for (final double[] e : EYES) {
            final Vec3 eye = at(e[0], e[1], e[2]), middle = at(0, 0, Feel.RADIUS);
            wheel.set(9, 4);
            final Grip g = take(eye, look(eye, middle, 0));
            final double end = Math.toDegrees(Math.asin(Feel.RADIUS / Math.hypot(e[1], e[2]))) + Feel.FOLLOWS - 10;
            double was = -1, all = 0;
            for (double up = 0.05; up < end; up += 0.05) {
                final double by = g.pull(eye, look(eye, middle, up));
                assertFalse(Double.isNaN(by), "still held " + up + " degrees up from " + e[2]);
                assertTrue(by > 0, "it never turns back");
                if (was > 0) assertTrue(Math.abs(by - was) < 0.1 * was, "from " + was + " to " + by + " at " + up);
                was = by;
                all += by;
            }
            assertTrue(all > 2, "one look up from " + e[2] + " turns it by " + all);
        }
    }

    @Test
    void farBesideTheWheelItSlipsOutOfTheHand() {
        final Vec3 eye = at(0, 0, 3), middle = at(0, 0, Feel.RADIUS);
        final double end = Math.toDegrees(Math.asin(Feel.RADIUS / 3));
        for (final int way : new int[] {-1, 1}) {
            assertFalse(Double.isNaN(take(eye, look(eye, middle, 0)).pull(eye, look(eye, middle, way * (end + Feel.FOLLOWS - 1)))));
            assertTrue(Double.isNaN(take(eye, look(eye, middle, 0)).pull(eye, look(eye, middle, way * (end + Feel.FOLLOWS + 1)))));
            // sideways: an arm's length beside it, then far away
            assertEquals(0, take(eye, look(eye, middle, 0)).pull(eye, look(eye, at(way * 0.9, 0, 0), 0)), 1e-6);
            assertTrue(Double.isNaN(take(eye, look(eye, middle, 0)).pull(eye, look(eye, at(way * 3, 0, 0), 0))));
        }
        assertTrue(Double.isNaN(take(eye, look(eye, middle, 0)).pull(at(0, 0, 0.5), look(eye, middle, 0))), "the eye went into the wheel");
    }
}
