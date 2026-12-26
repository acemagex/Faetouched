package dev.acemagex.instinct;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.instinct.way.View;
import org.junit.jupiter.api.Test;

/** The look of one who is held: turned to the holder, and their own given back however the hold ends. */
class ViewTest {
    /** Three frames a tick. */
    private static final double FRAME = 1 / 3.0;

    private final View view = new View();
    /** The look the player has, as the game would keep it. */
    private double yaw;
    private double pitch;

    /** Held for so many ticks by one whose eyes are so far off, while the mouse turns so many degrees a frame. */
    private void held(final double ticks, final double dx, final double dy, final double dz, final double mouse) {
        for (double t = 0; t < ticks; t += FRAME) {
            view.hold(FRAME, yaw + mouse, pitch, dx, dy, dz);
            took();
        }
    }

    private void free(final double ticks, final double mouse) {
        for (double t = 0; t < ticks; t += FRAME) {
            view.giveBack(FRAME, yaw + mouse, pitch);
            took();
        }
    }

    private void took() {
        yaw = view.yaw();
        pitch = view.pitch();
    }

    @Test
    void theLookIsTurnedToTheHolder() {
        held(View.SETTLES * 2, 0, 0, 3, 0);
        assertEquals(0, yaw, 0.1, "south");
        held(View.SETTLES * 2, -3, 0, 0, 0);
        assertEquals(90, yaw, 0.1, "west");
        held(View.SETTLES * 2, 0, 3, 3, 0);
        assertEquals(-45, pitch, 0.1, "up");
        held(View.SETTLES * 2, 0, -3, 3, 0);
        assertEquals(45, pitch, 0.1, "down");
    }

    @Test
    void itStartsAndStopsSoftlyAndNeverSwingsPast() {
        double last = 0;
        double most = 0;
        double first = -1;
        for (int i = 0; i < 60; i++) {
            held(FRAME, -3, 0, 0, 0); // a quarter turn
            final double step = yaw - last;
            if (first < 0) first = step;
            assertTrue(step >= -1e-4 && yaw <= 90 + 1e-4, "it swings past, or back");
            most = Math.max(most, step);
            last = yaw;
        }
        assertTrue(first < most / 2, "it starts with a jerk");
        yaw = 0;
        view.forget();
        held(View.SETTLES, -3, 0, 0, 0);
        assertTrue(yaw > 87, "it is slow: " + yaw);
        yaw = 0;
        view.forget();
        held(2 * FRAME, -3, 0, 0, 0);
        assertTrue(yaw < 45, "it is no ease: " + yaw);
    }

    @Test
    void theRateOfTheFramesMakesNoOdds() {
        final View slow = new View();
        final View fast = new View();
        slow.hold(4, 0, 0, -3, 0, 0);
        double at = 0;
        for (int i = 0; i < 40; i++) {
            fast.hold(0.1, at, 0, -3, 0, 0);
            at = fast.yaw();
        }
        assertEquals(slow.yaw(), at, 0.01);
    }

    @Test
    void theirOwnLookIsGivenBack() {
        yaw = 30;
        pitch = 10;
        held(FRAME, -3, -2, 1, 0);
        held(40, -3, -2, 1, 25); // however much they pull at the mouse
        assertEquals(Math.toDegrees(Math.atan2(3, 1)), yaw, 0.1, "the mouse turns it away");
        assertTrue(view.busy());
        free(View.SETTLES * 3, 0);
        assertEquals(30, yaw, 0.1);
        assertEquals(10, pitch, 0.1);
        assertFalse(view.busy(), "it never ends");
    }

    @Test
    void whatTheyTurnMeanwhileAddsToIt() {
        yaw = 30;
        held(40, -3, 0, 0, 0);
        for (int i = 0; i < 10; i++) free(FRAME, 2);
        free(View.SETTLES * 3, 0);
        assertEquals(50, yaw, 0.1);
    }

    @Test
    void aHoldThatEndsAtOnceOrComesAgainLosesNothing() {
        yaw = 30;
        held(1, -3, 0, 0, 0);
        free(1, 0);
        held(20, 3, 0, 0, 0); // taken again before all was given back
        free(View.SETTLES * 3, 0);
        assertEquals(30, yaw, 0.1);
    }

    @Test
    void theShorterWayRound() {
        yaw = 350;
        held(View.SETTLES * 2, -0.5, 0, 3, 0);
        assertTrue(yaw > 360 && yaw < 380, "it goes all the way round: " + yaw);
        free(View.SETTLES * 3, 0);
        assertEquals(350, yaw, 0.1);
    }

    @Test
    void oneStraightAboveTurnsThemNowhere() {
        yaw = 77;
        held(20, 0.01, 2, -0.02, 0);
        assertEquals(77, yaw, 0.01, "a holder overhead has no side");
        assertEquals(-90, pitch, 1);
        held(20, 0, 0, 0, 0);
        assertEquals(77, yaw, 0.01);
    }

    @Test
    void aNewBodyIsGivenNothing() {
        yaw = 30;
        held(20, -3, 0, 0, 0);
        view.forget();
        assertFalse(view.busy());
        yaw = 5;
        free(5, 0);
        assertEquals(5, yaw, 1e-4);
    }
}
