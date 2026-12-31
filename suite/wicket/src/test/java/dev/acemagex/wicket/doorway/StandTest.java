package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.doorway.Stand.Kind;
import dev.acemagex.wicket.doorway.Stand.Spot;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class StandTest {

    /** Where the player's eye is when they come into the castle. */
    private static final Vec3 ENTRY = new Vec3(0.5, 102.62, 4.5);
    private static final Stand[] BOTH = {Stand.LEFT, Stand.RIGHT};

    private static Vec3 towards(final Vec3 eye, final Vec3 p) {
        return p.subtract(eye).normalize();
    }

    private static Spot at(final Stand s, final Wheel w, final Vec3 eye, final double right, final double up, final double out) {
        return s.wheel(eye, towards(eye, s.point(right, up, out)), w);
    }

    @Test
    void oneOrbFloatsOnEachSideOfTheDoorBeforeTheWall() {
        assertTrue(Stand.LEFT.middle().x < Doorway.CASTLE.sill().x && Stand.RIGHT.middle().x > Doorway.CASTLE.sill().x);
        for (final Stand s : BOTH) {
            final Doorway.Place p = Doorway.CASTLE.place(s.middle());
            assertTrue(Math.abs(p.right()) - Feel.ORB > Doorway.CASTLE.wide() / 2, "beside the opening");
            assertTrue(s.middle().z - Feel.ORB > 0, "before the wall");
            // nothing of the open wheel reaches into the way through the door
            final double half = Feel.SIDE * (1 + Feel.CENTRED) / 2;
            for (final int side : new int[] {-1, 1}) assertTrue(Math.abs(Doorway.CASTLE.place(s.point(side * half, 0, Feel.RADIUS)).right()) > Doorway.CASTLE.wide() / 2, "beside the way through");
            // it is turned to the one who comes in, not away
            assertTrue(s.point(0, 0, 1).distanceTo(ENTRY) < s.middle().distanceTo(ENTRY) - 0.9);
        }
    }

    @Test
    void theOrbIsHitWhereItIs() {
        for (final Stand s : BOTH) {
            final Spot o = s.orb(ENTRY, towards(ENTRY, s.middle()));
            assertEquals(Kind.ORB, o.kind());
            assertEquals(s.middle().distanceTo(ENTRY), o.far(), 1e-9);
            assertNotNull(s.orb(ENTRY, towards(ENTRY, s.point(0, Feel.ORB * 0.95, 0))));
            assertNull(s.orb(ENTRY, towards(ENTRY, s.point(0, Feel.ORB * 1.3, 0))));
            assertNull(s.orb(ENTRY, towards(ENTRY, s.middle()).scale(-1)), "behind the back");
        }
    }

    @Test
    void whoeverWalksThroughAnOrbHasNoGlassBeforeTheirEyes() {
        final Stand s = Stand.LEFT;
        // the last one just before it, where the picture would begin to cut into it
        for (final double near : new double[] {0, 0.2, Feel.ORB * (1 + Feel.GROWS) + 0.05}) {
            final Vec3 eye = s.point(0, 0, near);
            assertEquals(0, s.orbSeen(eye));
            assertNull(s.orb(eye, towards(eye, s.point(0, 0.01, 0))));
        }
        assertNotNull(s.orb(s.point(0, 0, 0.6), towards(s.point(0, 0, 0.6), s.middle())));
        assertEquals(1, s.orbSeen(s.point(0, 0, 1)));
        assertEquals(1, s.orbSeen(ENTRY));
    }

    /** From every place in the room and with every field of view the game offers: whoever looks at the wheel's middle can read what is in it. */
    @Test
    void theWordsAreInViewFromEverywhere() {
        int over = 0, low = 0;
        for (final Stand s : BOTH) {
            for (int half = 15; half <= 55; half += 5) {
                final double sees = Math.tan(Math.toRadians(half));
                for (double far = Feel.LOW_OUT + 0.1; far < 9; far += 0.05) {
                    final Vec3 eye = s.point(0, 0.02, far);
                    for (final double high : new double[] {0.125, 0.315, Feel.WORDS_HIGH}) {
                        final boolean close = s.tooClose(eye, half, false);
                        final Stand.Lines l = s.lines(eye, half, high, close ? 1 : 0);
                        final String where = half + " degrees, " + far + " away, " + high + " high: " + l;
                        assertTrue(l.up() + high * l.size() - 0.02 <= sees * (far - l.out()), where);
                        assertTrue(l.up() > 0 && l.size() > 0 && l.size() <= 1, where);
                        if (close) low++;
                        else over++;
                    }
                }
            }
        }
        assertTrue(over > 1000 && low > 1000, over + " over the wheel, " + low + " low");
    }

    @Test
    void whoeverComesInReadsThemOverTheWheelAndCloseUpTheyLieBeforeIt() {
        for (final Stand s : BOTH) {
            assertTrue(!s.tooClose(ENTRY, 35, false) && !s.tooClose(ENTRY, 35, true));
            assertEquals(new Stand.Lines(Feel.WORDS_UP, Feel.ARROW_OUT, 1), s.lines(ENTRY, 35, 0.3, 0));
            final Vec3 near = s.point(0, 0, 2);
            assertTrue(s.tooClose(near, 35, false));
            final Stand.Lines l = s.lines(near, 35, 0.3, 1);
            assertTrue(l.out() > Feel.RADIUS + 0.02, "before every thumbnail");
            assertTrue(l.up() > Feel.SIDE * (1 + Feel.CENTRED) / 2, "over the one in the centre");
        }
    }

    /** Somebody who stands at the border and sways doesn't make them jump up and down. */
    @Test
    void atTheBorderTheWordsStayWhereTheyAre() {
        final Stand s = Stand.LEFT;
        double border = 1;
        while (s.tooClose(s.point(0, 0, border), 35, false)) border += 0.01;
        assertTrue(border > 2 && border < 4, "it lies at " + border);
        assertTrue(s.tooClose(s.point(0, 0, border + 0.1), 35, true));
        assertTrue(!s.tooClose(s.point(0, 0, border + Feel.LOW_BACK + 0.1), 35, true));
    }

    @Test
    void whatIsLookedAtIsWhatIsDrawnThere() {
        for (final Stand s : BOTH) {
            for (final double off : new double[] {0, 0.3, -0.44}) {
                final Wheel w = new Wheel(9, 4);
                w.grab();
                w.pull(off);
                w.step(0.01);
                for (long p = 3; p <= 5; p++) {
                    final double a = Stand.angle(w, p);
                    final Spot hit = at(s, w, ENTRY, 0.1, Stand.up(a), Stand.out(a));
                    assertEquals(Kind.THUMBNAIL, hit.kind());
                    assertEquals(p, hit.place());
                }
            }
        }
    }

    @Test
    void theLaterOnesComeFromBelowAndLeanAwayAtTheTop() {
        final Wheel w = new Wheel(9, 4);
        assertTrue(Stand.up(Stand.angle(w, 5)) < Stand.up(Stand.angle(w, 4)));
        assertTrue(Stand.up(Stand.angle(w, 3)) > Stand.up(Stand.angle(w, 4)));
        assertTrue(Stand.out(Stand.angle(w, 3)) < Stand.out(Stand.angle(w, 4)));
        // the one in the centre in full, the last ones gone before they would jump out of sight
        assertEquals(1, Stand.seen(0));
        assertTrue(Stand.seen(Stand.angle(w, Stand.last(w) + 1)) == 0 && Stand.seen(Stand.angle(w, Stand.first(w) - 1)) == 0);
    }

    @Test
    void theButtonsAreWhereTheyAreDrawn() {
        final Wheel w = new Wheel(9, 4);
        for (final Stand s : BOTH) {
            assertEquals(Kind.UP, at(s, w, ENTRY, 0, Feel.ARROW_UP, Feel.ARROW_OUT).kind());
            assertEquals(Kind.DOWN, at(s, w, ENTRY, 0, -Feel.ARROW_UP, Feel.ARROW_OUT).kind());
            assertEquals(Kind.PLUS, at(s, w, ENTRY, s.away() * Feel.BUTTON_ASIDE, Feel.BUTTON_UP, Feel.BUTTON_OUT).kind());
            assertEquals(Kind.MINUS, at(s, w, ENTRY, s.away() * Feel.BUTTON_ASIDE, -Feel.BUTTON_UP, Feel.BUTTON_OUT).kind());
            // plus and minus stand on the side away from the door
            final double plus = Math.abs(Doorway.CASTLE.place(s.point(s.away() * Feel.BUTTON_ASIDE, 0, Feel.BUTTON_OUT)).right());
            assertTrue(plus > Math.abs(Doorway.CASTLE.place(s.point(0, 0, Feel.BUTTON_OUT)).right()));
        }
    }

    /** A punch closes the menu only where nothing of it is, and an empty wheel can still be punched beside. */
    @Test
    void outsideIsOutside() {
        final Wheel empty = new Wheel(0, 0), few = new Wheel(1, 0);
        for (final Stand s : BOTH) {
            for (final Wheel w : new Wheel[] {empty, few}) {
                assertNull(s.wheel(ENTRY, towards(ENTRY, Doorway.CASTLE.point(0, 2, 0)), w), "the door");
                assertNull(s.wheel(ENTRY, new Vec3(0, -1, 0), w), "the floor");
                assertNull(s.wheel(ENTRY, new Vec3(0, 0, 1), w), "behind the back");
                assertNull(at(s, w, ENTRY, 0, Feel.WORDS_UP + 1, 0), "over it");
                assertEquals(Kind.MENU, at(s, w, ENTRY, 0.2, Feel.WORDS_UP + 0.1, Feel.ARROW_OUT).kind(), "its words");
            }
            assertEquals(Kind.WHEEL, at(s, few, ENTRY, 0, -0.6, 0.6 * Feel.RADIUS).kind(), "an empty place can be grabbed");
        }
    }

    @Test
    void aWorldStaysUnderTheHand() {
        // a look that turns by one place at the wheel's front turns the wheel by one place, but for the grip
        final double far = 3, one = Math.toDegrees(Feel.RADIUS * Math.toRadians(Feel.STEP) / far);
        assertEquals(Feel.GRIP, Stand.pulled(one, far), 1e-9);
        assertEquals(-Feel.GRIP, Stand.pulled(-one, far), 1e-9);
    }
}
