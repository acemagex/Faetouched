package dev.acemagex.wicket.picture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

class RiseTest {

    private static final double FRAME = 1 / 60.0;

    /** Lets it run and looks at every picture on the way. */
    private static double run(final Rise rise, final double seconds, final double frame, final DoubleUnaryOperator says) {
        double before = rise.shown();
        for (int i = 0; i < Math.round(seconds / frame); i++) {
            final double now = rise.step(says.applyAsDouble(i * frame), frame);
            assertTrue(now >= before, "it went back from " + before + " to " + now);
            assertTrue(now <= 1, "beyond the end: " + now);
            before = now;
        }
        return before;
    }

    @Test
    void neverGoesBackWhateverItIsTold() {
        final Rise rise = new Rise();
        final double high = run(rise, 6, FRAME, t -> 0.5);
        assertTrue(high >= 0.5, "it falls short: " + high);
        run(rise, 6, FRAME, t -> 0.1);
        run(rise, 6, FRAME, t -> t % 1 < 0.5 ? 0 : 0.6);
        run(rise, 6, FRAME, t -> -3);
        // it has crept past what it hears next
        run(new Rise(), 16, FRAME, t -> t < 14 ? 0.5 : 0.51);
    }

    @Test
    void movesInEverySecondOfAStandstill() {
        for (final double at : new double[] {0, 0.3, 0.8}) {
            final Rise rise = new Rise();
            double before = run(rise, 3, FRAME, t -> at);
            for (int second = 0; second < 10; second++) {
                final double now = run(rise, 1, FRAME, t -> at);
                assertTrue(now - before > 0.0004, "at " + at + " it stood still in second " + second + ": " + (now - before));
                before = now;
            }
            assertTrue(before <= at + Rise.AHEAD, "it promises too much: " + before + " at " + at);
        }
    }

    @Test
    void isNeverDoneBeforeTheCastleIs() {
        final Rise rise = new Rise();
        assertTrue(run(rise, 600, FRAME, t -> 0.97) < 0.99);
    }

    @Test
    void comesToTheEndSoonAfterTheCastle() {
        final Rise rise = new Rise();
        run(rise, 2, FRAME, t -> 0.4);
        assertEquals(1, run(rise, 3, FRAME, t -> 1), "to the very end, so that the last window is lit");
    }

    @Test
    void aJumpBecomesAWay() {
        final Rise rise = new Rise();
        double before = 0, pace = 0;
        for (int i = 0; i < 300; i++) {
            final double now = rise.step(1, FRAME), step = now - before;
            assertTrue(step < 0.022, "a jump of " + step + " in one picture");
            assertTrue(Math.abs(step - pace) < 0.0035, "a jolt: from " + pace + " to " + step);
            before = now;
            pace = step;
        }
    }

    @Test
    void aHitchIsNoLeap() {
        final Rise hitch = new Rise(), smooth = new Rise();
        hitch.step(1, 4);
        smooth.step(1, Rise.LONGEST);
        assertEquals(smooth.shown(), hitch.shown());
        assertEquals(hitch.shown(), hitch.step(1, -1), "a clock that runs back changes nothing");
    }

    @Test
    void isTheSameOnASlowAndAFastScreen() {
        final Rise slow = new Rise(), fast = new Rise();
        for (int i = 0; i < 12; i++) {
            final double says = i / 12.0;
            assertEquals(run(slow, 0.5, 1 / 30.0, t -> says), run(fast, 0.5, 1 / 240.0, t -> says), 0.004);
        }
    }
}
