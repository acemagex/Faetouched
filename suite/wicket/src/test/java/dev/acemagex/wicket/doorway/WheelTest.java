package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WheelTest {

    private static final double[] RATES = {20, 60, 144, 240, 37.3};

    /** A hand that moves evenly for a while and lets go. */
    private static Wheel flicked(final int things, final double speed, final double rate) {
        final Wheel w = new Wheel(things, 0);
        w.grab();
        for (double t = 0; t < 0.5; t += 1 / rate) {
            w.pull(speed / rate);
            w.step(1 / rate);
        }
        w.letGo();
        return w;
    }

    private static int run(final Wheel w, final double seconds, final double rate) {
        int came = 0;
        final long pictures = Math.round(seconds * rate);
        for (long i = 0; i < pictures; i++) came += w.step(1 / rate);
        return came;
    }

    @Test
    void itFollowsTheHandExactly() {
        final Wheel w = new Wheel(12, 3);
        w.grab();
        w.pull(0.4);
        w.pull(0.35);
        w.step(0.01);
        assertEquals(3.75, w.at(), 1e-12);
        w.pull(-2);
        w.step(0.01);
        assertEquals(1.75, w.at(), 1e-12);
        assertTrue(w.held());
        // held still, it stays where it is, between two worlds
        run(w, 3, 60);
        assertEquals(1.75, w.at(), 1e-12);
    }

    @Test
    void aFlickRunsOnAndSettlesInTheDeadCentre() {
        final Wheel w = flicked(12, 9, 60);
        final double let = w.at();
        assertEquals(9, w.speed(), 0.01, "it flies as fast as the hand went");
        run(w, 8, 60);
        assertEquals(Math.rint(w.at()), w.at(), 1e-12, "dead centre");
        assertEquals(0, w.speed(), 1e-12);
        assertTrue(w.settled());
        // braked from 9 to the slow speed, and then to the nearest
        assertEquals(let + (9 - Feel.SLOW) / Feel.DAMPING, w.at(), 0.51);
    }

    @Test
    void aHandThatRestsBeforeLettingGoThrowsNothing() {
        final Wheel w = flicked(12, 9, 60);
        w.grab();
        for (int i = 0; i < 30; i++) {
            w.pull(0.15);
            w.step(1 / 60.0);
        }
        run(w, 0.5, 60);
        final double here = w.at();
        w.letGo();
        run(w, 3, 60);
        assertEquals(here, w.at(), 0.5);
    }

    /** The same way in the same time, whatever the computer. */
    @Test
    void everyFrameRateMovesItAlike() {
        for (final double speed : new double[] {-31, -4.2, 0.7, 2.9, 17, 44}) {
            for (final double after : new double[] {0.1, 0.5, 1.2, 2.5}) {
                final Wheel one = thrown(speed);
                one.step(after);
                for (final double rate : RATES) {
                    final Wheel w = thrown(speed);
                    final int n = (int) (after * rate);
                    for (int i = 0; i < n; i++) w.step(1 / rate);
                    w.step(after - n / rate);
                    assertEquals(one.at(), w.at(), 2 * 1e-3, speed + " worlds a second, after " + after + " s at " + rate);
                }
            }
        }
    }

    /** Let go near place 0 with exactly this speed: the hand moved so for long enough. */
    private static Wheel thrown(final double speed) {
        final Wheel w = new Wheel(50, 0);
        w.grab();
        w.pull(speed * 100);
        w.step(100);
        w.set(50, 0);
        w.letGo();
        return w;
    }

    @Test
    void theCentreIsNeverLeftForAFarWorld() {
        // slower than the slow speed: it goes to the nearest, back or on
        for (final double off : new double[] {-0.49, -0.3, 0.1, 0.45}) {
            final Wheel w = new Wheel(9, 4);
            w.grab();
            w.pull(off);
            w.step(0.1);
            run(w, 1, 60);
            w.letGo();
            run(w, 3, 60);
            assertEquals(4, w.at(), 1e-12);
        }
    }

    @Test
    void afterTheLastTheFirstComesAgain() {
        final Wheel w = new Wheel(9, 8);
        w.next(1);
        run(w, 2, 60);
        assertEquals(0, w.centred());
        assertEquals(9, w.at(), 1e-12);
        w.next(-1);
        w.next(-1);
        run(w, 2, 60);
        assertEquals(7, w.centred());
    }

    @Test
    void withFewWorldsNoneIsSeenTwice() {
        final double seen = Feel.GONE / Feel.STEP;
        for (int n = 1; n <= 12; n++) {
            final Wheel w = new Wheel(n, 0);
            for (double at = -20; at < 20; at += 0.13) {
                final java.util.Set<Integer> there = new java.util.HashSet<>();
                for (long p = (long) Math.ceil(at - seen); p <= at + seen; p++) if (w.thing(p) >= 0) assertTrue(there.add(w.thing(p)), n + " worlds, one twice at " + at);
            }
        }
    }

    @Test
    void itNeverSettlesWhereNothingIs() {
        for (int n = 1; n < Feel.PLACES; n++) {
            for (double speed = -20; speed <= 20; speed += 1.7) {
                final Wheel w = flicked(n, speed, 60);
                run(w, 10, 60);
                assertTrue(w.settled());
                assertTrue(w.centred() >= 0, n + " worlds, flicked with " + speed);
            }
        }
    }

    @Test
    void eachWorldThatComesToTheCentreIsHeardOnce() {
        final Wheel w = new Wheel(20, 0);
        w.turnTo(6);
        assertEquals(6, run(w, 3, 60));
        assertEquals(0, run(w, 3, 60), "it stands");
        w.turnTo(6);
        assertEquals(0, run(w, 3, 60), "it was there");
        // over the empty places one hears nothing until a world comes
        final Wheel few = new Wheel(2, 1);
        few.next(1);
        assertEquals(1, run(few, 3, 60));
        assertEquals(0, few.centred());
        // and one hears as many at any frame rate
        for (final double rate : RATES) assertEquals(6, run(turnedTo(6), 3, rate), "at " + rate);
    }

    private static Wheel turnedTo(final long place) {
        final Wheel w = new Wheel(20, 0);
        w.turnTo(place);
        return w;
    }

    @Test
    void toAWorldItGoesTheShorterWayRound() {
        final Wheel w = new Wheel(20, 0);
        w.turnTo(w.placeOf(17));
        assertEquals(3, run(w, 3, 60), "three back, not seventeen on");
        assertEquals(17, w.centred());
        w.turnTo(w.placeOf(2));
        assertEquals(5, run(w, 3, 60));
        assertEquals(2, w.centred());
        // with empty places too
        for (int n = 1; n < Feel.PLACES; n++) {
            for (int from = 0; from < n; from++) {
                final Wheel few = new Wheel(n, from);
                few.turnTo(few.placeOf(0));
                run(few, 3, 60);
                assertEquals(0, few.centred(), n + " worlds, from " + from);
            }
        }
    }

    @Test
    void aClickMeansWhatCameToStay() {
        final Wheel w = new Wheel(20, 0);
        assertTrue(w.settled());
        w.turnTo(5);
        run(w, 0.05, 60);
        assertFalse(w.settled(), "others come by");
        run(w, 1, 60);
        assertTrue(w.settled());
        w.grab();
        assertFalse(w.settled());
    }

    @Test
    void itCanBeCaughtInFlight() {
        final Wheel w = flicked(20, 30, 60);
        run(w, 0.2, 60);
        assertTrue(w.speed() > 10);
        w.grab();
        final double here = w.at();
        run(w, 0.3, 60);
        assertEquals(here, w.at(), 1e-12);
        w.letGo();
        run(w, 2, 60);
        assertEquals(here, w.at(), 0.51);
    }

    @Test
    void aChangedListKeepsTheCentre() {
        final Wheel w = new Wheel(9, 5);
        // one before it is gone
        w.set(8, 4);
        run(w, 2, 60);
        assertEquals(4, w.centred());
        w.set(0, 0);
        assertEquals(-1, w.centred());
        w.grab();
        w.next(1);
        w.turnTo(3);
        w.pull(4);
        run(w, 1, 60);
        assertEquals(0, w.at(), 1e-12, "an empty wheel stands still");
        w.set(3, 0);
        run(w, 2, 60);
        assertEquals(0, w.centred());
    }

    @Test
    void theOrbIsGoneBeforeTheWheelComes() {
        final Bloom b = new Bloom();
        assertEquals(1, b.orb());
        assertEquals(0, b.wheel());
        b.open(true);
        for (int i = 0; i < 300; i++) {
            b.step(0.002);
            assertTrue(b.orb() == 0 || b.wheel() == 0, "both at once");
        }
        assertEquals(0, b.orb());
        assertEquals(1, b.wheel());
        // closed again half way, it goes back from where it is
        b.open(false);
        b.step(0.1);
        final double half = b.wheel();
        assertTrue(half > 0 && half < 1);
        b.open(true);
        b.step(0.001);
        assertEquals(half, b.wheel(), 0.02);
    }
}
