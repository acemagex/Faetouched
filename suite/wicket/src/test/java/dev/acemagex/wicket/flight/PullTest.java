package dev.acemagex.wicket.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.wicket.flight.Way.Eye;
import org.junit.jupiter.api.Test;

class PullTest {

    private static final Eye DOOR = new Eye(0.5, 102.62, -0.5, 180, 0);

    private static Eye after(final Pull p, final double part) {
        return p.at(part * p.seconds());
    }

    private static double apart(final Eye a, final Eye b) {
        return Math.sqrt(Math.pow(a.x() - b.x(), 2) + Math.pow(a.y() - b.y(), 2) + Math.pow(a.z() - b.z(), 2));
    }

    @Test
    void beginsInTheirEyesAndEndsInTheDoor() {
        final Eye own = new Eye(3, 102.2, 12, 75, 30);
        final Pull p = new Pull(own, DOOR);
        assertEquals(own, p.at(0));
        assertEquals(own, p.at(-1));
        for (final double end : new double[] {p.seconds(), 9}) {
            assertEquals(0, apart(DOOR, p.at(end)), 1e-9);
            assertEquals(180, p.at(end).yaw(), 1e-9);
            assertEquals(0, p.at(end).pitch(), 1e-9);
        }
    }

    /** A pull, not a cut and not a flight: each tenth of it goes farther than the one before. */
    @Test
    void gathersSpeedAllTheWay() {
        final Pull p = new Pull(new Eye(0.5, 102.62, 19.5, 180, 0), DOOR);
        double last = 0;
        for (int i = 1; i <= 10; i++) {
            final double step = apart(after(p, i / 10.0), after(p, (i - 1) / 10.0));
            assertTrue(step > last, "tenth " + i + " goes " + step + " after " + last);
            last = step;
        }
        assertEquals(20 * 0.25, apart(after(p, 0.5), after(p, 0)), 1e-9, "a quarter of the way in half of the time");
    }

    @Test
    void looksAtTheDoorWhileItIsStillSlow() {
        final Pull p = new Pull(new Eye(0.5, 102.62, 19.5, 0, -40), DOOR);
        assertEquals(180, Math.abs(after(p, 0.6).yaw()), 1e-9);
        assertEquals(0, after(p, 0.6).pitch(), 1e-9);
        assertTrue(apart(after(p, 0.6), after(p, 0)) < p.blocks() * 0.4);
    }

    /** The game gives a player any number of turns. */
    @Test
    void neverTurnsTheLongWayRound() {
        for (final double yaw : new double[] {-170, 170, 530, -900, 10}) {
            final Pull p = new Pull(new Eye(0.5, 102.62, 9, yaw, 0), DOOR);
            final double turn = p.at(9).yaw() - yaw;
            assertTrue(Math.abs(turn) <= 180, "from " + yaw + " by " + turn);
            assertEquals(180, Math.abs(Math.IEEEremainder(p.at(9).yaw(), 360)), 1e-9);
        }
    }

    /** Somebody beside the door, close to its wall: they come round before it, and not through the post. */
    @Test
    void comesInFromTheFront() {
        final Pull p = new Pull(new Eye(6, 102.62, 0.4, 90, 0), DOOR);
        for (int i = 0; i <= 50; i++) {
            final Eye e = after(p, i / 50.0);
            assertTrue(Math.abs(e.x() - 0.5) < 1.3 || e.z() > 0.35, "the post is in the way at " + e);
        }
    }

    @Test
    void isNeverLongerThanItMayBe() {
        assertEquals(0.25, new Pull(DOOR, DOOR).seconds(), 1e-9);
        assertEquals(0.4, new Pull(new Eye(40, 90, 80, 0, 0), DOOR).seconds(), 1e-9);
        assertTrue(new Pull(new Eye(0.5, 102.62, 4.5, 180, 0), DOOR).seconds() < 0.3);
    }
}
