package dev.acemagex.handandhearth.stack;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.handandhearth.stack.Presses.Act;
import org.junit.jupiter.api.Test;

/** A use key held down presses again every 4 ticks. */
class PressesTest {

    private static final int ONE = 1;
    private static final int OTHER = 2;
    private static final int TICK_MS = 50;

    private final Presses presses = new Presses();

    /** At a server that keeps up. */
    private boolean may(final int player, final Act act, final long tick) {
        return presses.may(player, act, tick, tick * TICK_MS);
    }

    @Test
    void aHeldKeyGoesOnWithWhatItBegan() {
        for (int t = 0; t <= 40; t += 4) assertTrue(may(ONE, Act.LAY, t), "at " + t);
        for (int t = 44; t <= 80; t += 4) assertFalse(may(ONE, Act.LIFT, t), "at " + t);
        assertTrue(may(ONE, Act.LAY, 84));
    }

    @Test
    void aNewPressMayDoTheOther() {
        assertTrue(may(ONE, Act.LIFT, 0));
        assertFalse(may(ONE, Act.LAY, Presses.HELD - 1));
        assertTrue(may(ONE, Act.LAY, 2 * Presses.HELD - 1));
    }

    /** What a lift put into the hand is not used by the press that lifted it, for as long as that is held. */
    @Test
    void aHeldKeyIsKnownByWhatItDid() {
        assertFalse(presses.goesOn(ONE, Act.LIFT, 0, 0));
        assertTrue(may(ONE, Act.LIFT, 0));
        assertFalse(presses.goesOn(ONE, Act.LAY, 4, 4 * TICK_MS));
        assertFalse(presses.goesOn(OTHER, Act.LIFT, 4, 4 * TICK_MS));
        for (int t = 4; t <= 40; t += 4) assertTrue(presses.goesOn(ONE, Act.LIFT, t, t * TICK_MS), "at " + t);
        assertFalse(presses.goesOn(ONE, Act.LIFT, 40 + Presses.HELD, (40 + Presses.HELD) * TICK_MS));
    }

    @Test
    void eachPlayerHasTheirOwn() {
        assertTrue(may(ONE, Act.LAY, 0));
        assertTrue(may(OTHER, Act.LIFT, 1));
        assertTrue(may(ONE, Act.LAY, 2));
    }

    /** A second passes in one tick, and the presses of that second come together after it. */
    @Test
    void aServerThatStoodStillSeesOneKeyHeld() {
        assertTrue(presses.may(ONE, Act.LIFT, 100, 5000));
        assertFalse(presses.may(ONE, Act.LAY, 101, 6000));
    }

    /** It then runs 20 ticks between two presses. */
    @Test
    void aServerThatCatchesUpSeesOneKeyHeld() {
        assertTrue(presses.may(ONE, Act.LIFT, 100, 5000));
        assertFalse(presses.may(ONE, Act.LAY, 120, 5200));
    }

    /** Another world opened in the same game begins at an earlier time. */
    @Test
    void anEarlierTimeIsANewPress() {
        assertTrue(presses.may(ONE, Act.LAY, 1000, 5000));
        assertTrue(presses.may(ONE, Act.LIFT, 3, 9000));
    }
}
