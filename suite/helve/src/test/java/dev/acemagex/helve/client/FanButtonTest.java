package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.client.FanHand.Act;
import dev.acemagex.helve.client.FanHand.Under;
import org.junit.jupiter.api.Test;

/** One button, and the fans that come and go while it is pressed. */
class FanButtonTest {

    private static final Under SEED = new Under("seed", 1, false, 0);

    /** A press the game told of, down over a tick's end. */
    private static FanButton down() {
        final FanButton b = new FanButton();
        b.clicked();
        b.tick(true);
        return b;
    }

    @Test
    void aClickStillToComeIsOneOnTheFanThatCameFirst() {
        final FanButton b = new FanButton();
        b.tick(false);
        final FanHand h = b.hand(true);   // the button went down, the fan came, and only now the game tells of the click
        b.clicked();
        assertEquals(Act.PICK, h.press(SEED, false));
    }

    @Test
    void aPressToldOfBeforeTheFanCameIsNoClickOnIt() {
        final FanHand h = down().hand(true);
        assertEquals(Act.NONE, h.press(SEED, false), "the game says it again while the button stays down");
        for (int i = 0; i < 6; i++) h.tick(true, SEED);
        assertEquals(Act.PICK, h.tick(false, SEED), "but it is picked from by letting go");
    }

    @Test
    void aPressOnAFanThatWentIsUsedUpAndDoesNothingInTheNext() {
        for (final boolean told : new boolean[] {true, false}) {
            final FanButton b = told ? down() : new FanButton();
            assertFalse(b.used());
            b.over(true);
            assertTrue(b.taken());
            assertTrue(b.used(), "whoever closed it: the server, the left button, or a step too far");
            final FanHand next = b.hand(true);
            b.clicked();
            assertEquals(Act.NONE, next.press(SEED, false));
            b.tick(true);
            assertTrue(b.used(), "for as long as it is down");
            assertEquals(Act.NONE, next.tick(true, SEED));
            b.tick(false);
            assertTrue(b.used(), "and in the tick it comes up");
            assertFalse(b.taken());
            assertEquals(Act.NONE, next.tick(false, SEED));
            b.tick(false);
            assertFalse(b.used());
        }
    }

    @Test
    void aFanThatGoesWithTheButtonUpTakesNothing() {
        final FanButton b = new FanButton();
        b.over(false);
        assertFalse(b.taken());
        assertFalse(b.used());
    }

    /** Fast fingers: the button is down again before a tick has seen it up. */
    @Test
    void theNextPressIsNotUsedUpByTheOneBeforeIt() {
        final FanButton b = down();
        b.tick(false);
        b.use();   // letting go picked
        assertTrue(b.used());
        b.clicked();
        assertFalse(b.used());
        b.tick(true);
        assertFalse(b.used());

        final FanButton untold = down();
        untold.tick(false);
        untold.use();
        untold.tick(true);   // the game kept that click to itself, as for a player with their hands busy
        assertFalse(untold.used());
    }

    @Test
    void aPressDownAndUpWithinATickIsUsedUntilItsEnd() {
        final FanButton b = new FanButton();
        final FanHand h = b.hand(false);
        b.clicked();
        assertEquals(Act.PICK, h.press(SEED, false));
        b.use();
        b.over(false);
        b.tick(false);
        assertTrue(b.used());
        b.tick(false);
        assertFalse(b.used());
    }

    /** As above, and the one before it picked or closed a fan by the click itself. */
    @Test
    void aPressSoonerThanATickIsNotTakenWithTheOneBeforeIt() {
        final FanButton b = down();
        b.use();
        b.over(true);
        assertTrue(b.taken());
        b.pressed();
        assertFalse(b.taken());
        final FanHand h = b.hand(true);
        b.clicked();
        assertFalse(b.used());
        assertEquals(Act.PICK, h.press(SEED, false), "a click still to come");
        b.tick(true);
        assertFalse(b.used());
    }

    @Test
    void aPressUsedUpPicksNothingFromTheNextFanHoweverLongItIsHeld() {
        final FanButton b = down();
        b.over(true);
        final FanHand next = b.hand(true);
        for (int i = 0; i < 12; i++) {
            b.tick(true);
            assertEquals(Act.NONE, next.tick(true, SEED));
        }
        b.tick(false);
        assertEquals(Act.NONE, next.tick(false, SEED));
    }

    /** A screen that opens lets go of every key, so the fan closes in the tick the button comes up. */
    @Test
    void aPressThatAScreenEndedWasOnTheFanItClosed() {
        final FanButton b = down();
        b.tick(false);
        b.over(false);
        assertTrue(b.used());
        assertFalse(b.taken());
        b.tick(false);
        assertFalse(b.used());
    }
}
