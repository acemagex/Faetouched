package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.client.FanHand.Act;
import dev.acemagex.helve.client.FanHand.Under;
import org.junit.jupiter.api.Test;

/** What the button does to a fan. */
class FanHandTest {

    private static final Under SEED = new Under("seed", 1, false, 0);
    private static final Under GREY = new Under("poor", 2, true, 0);
    private static final Under CAP = new Under("cap", 3, false, 5);

    private static void hold(final FanHand h, final Under at, final int ticks) {
        for (int i = 0; i < ticks; i++) assertEquals(Act.NONE, h.tick(true, at), "nothing is picked while the button is down");
    }

    // ---- it opened while the button was down

    @Test
    void lettingGoPicksWhatLiesThere() {
        final FanHand h = new FanHand(true, false);
        hold(h, null, 5);
        hold(h, SEED, 1);
        assertEquals(Act.PICK, h.tick(false, SEED));
    }

    @Test
    void lettingGoOnNothingClosesIt() {
        final FanHand h = new FanHand(true, false);
        hold(h, null, 5);
        assertEquals(Act.CLOSE, h.tick(false, null));
    }

    @Test
    void aTapOnlyOpensIt() {
        for (final Under at : new Under[] {null, SEED}) {
            final FanHand h = new FanHand(true, false);
            hold(h, at, 3);
            assertEquals(Act.NONE, h.tick(false, at), "the same with a slow server and a fast one");
            assertEquals(Act.PICK, h.press(SEED, false));
        }
    }

    @Test
    void aQuickFlickStillPicks() {
        final FanHand h = new FanHand(true, false);
        hold(h, null, 1);
        assertEquals(Act.PICK, h.tick(false, SEED));
    }

    @Test
    void aPressThatPickedInOneFanDoesNothingInTheNext() {
        for (final Under at : new Under[] {null, SEED, CAP}) {
            final FanHand h = new FanHand(true, true);
            hold(h, at, 20);
            assertEquals(-1, h.bar(0));
            assertEquals(Act.NONE, h.tick(false, at));
            assertEquals(Act.PICK, h.press(SEED, false), "the next click is a new one");
        }
    }

    @Test
    void readingAPriceWithTheButtonDownNeverBuys() {
        final FanHand h = new FanHand(true, false);
        hold(h, CAP, 100);
        assertTrue(h.ready());
        hold(h, SEED, 1);   // looked away: the bar is empty
        hold(h, CAP, 3);
        assertEquals(Act.USED, h.tick(false, CAP), "let go early");
    }

    @Test
    void aFullBarIsPickedByLettingGo() {
        final FanHand h = new FanHand(true, false);
        hold(h, CAP, 6);
        assertEquals(1, h.bar(0));
        assertEquals(Act.PICK, h.tick(false, CAP));
    }

    @Test
    void theRepeatsOfAButtonThatIsDownAreNoClicks() {
        final FanHand h = new FanHand(true, false);
        assertEquals(Act.NONE, h.press(SEED, false));
        assertEquals(Act.NONE, h.press(null, false));
    }

    @Test
    void aGreyChoiceIsNotPickedAndTheFanStaysToBeRead() {
        final FanHand h = new FanHand(true, false);
        hold(h, GREY, 2);
        assertEquals(Act.NONE, h.tick(false, GREY));
        assertEquals(Act.PICK, h.press(SEED, false), "from then on a click picks");
    }

    /** Another mod may count the same press: let go on what can't be picked so, it was still meant for the fan. */
    @Test
    void lettingGoOnWhatCannotBePickedUsesThePressUp() {
        for (final Under at : new Under[] {GREY, CAP}) {
            final FanHand turned = new FanHand(true, false);
            hold(turned, SEED, 2);
            assertEquals(Act.USED, turned.tick(false, at), "turned to it and let go at once");
            assertEquals(Act.PICK, turned.press(SEED, false), "the fan stays");
            final FanHand stayed = new FanHand(true, false);
            hold(stayed, at, 2);
            assertEquals(Act.NONE, stayed.tick(false, at), "a tap where the fan opened may be the second click of the one that opened it");
        }
    }

    // ---- it opened with the button up

    @Test
    void aClickPicksAtOnce() {
        final FanHand h = new FanHand(false, false);
        assertEquals(Act.NONE, h.tick(false, SEED));
        assertEquals(Act.PICK, h.press(SEED, false));
    }

    @Test
    void aClickOnNothingClosesItAndOneOnGreyDoesNothing() {
        assertEquals(Act.CLOSE, new FanHand(false, false).press(null, false));
        assertEquals(Act.NONE, new FanHand(false, false).press(GREY, false));
    }

    @Test
    void aClickIsTooShortForAHold() {
        final FanHand h = new FanHand(false, false);
        assertEquals(Act.NONE, h.press(CAP, false));
        hold(h, CAP, 2);
        assertEquals(Act.NONE, h.tick(false, CAP));
        assertEquals(Act.NONE, h.press(CAP, false));
        hold(h, CAP, 6);
        assertEquals(Act.PICK, h.tick(false, CAP));
    }

    @Test
    void aPressThatSlidesOffPicksNothing() {
        final FanHand h = new FanHand(false, false);
        assertEquals(Act.NONE, h.press(CAP, false));
        hold(h, CAP, 6);
        assertEquals(Act.NONE, h.tick(false, SEED));
        assertEquals(-1, h.bar(0));
    }

    @Test
    void anotherOfferUnderTheSameNameEmptiesTheBar() {
        final FanHand h = new FanHand(true, false);
        hold(h, CAP, 6);
        hold(h, new Under("cap", 4, false, 5), 1);
        assertEquals(0, h.bar(0));
    }

    /** With nothing in the middle the second of two quick clicks would close what the first one opened, seen or not. */
    @Test
    void aClickOnNothingClosesNoFanThatHasOnlyJustCome() {
        final FanHand h = new FanHand(false, false);
        assertEquals(Act.USED, h.press(null, true));
        assertEquals(Act.NONE, h.press(null, false), "the game says it again while the button stays down");
        for (int i = 0; i < 12; i++) assertEquals(Act.NONE, h.tick(true, null));
        assertEquals(Act.NONE, h.tick(false, null));
        assertEquals(Act.CLOSE, h.press(null, false));
        assertEquals(Act.PICK, new FanHand(false, false).press(SEED, true));
        assertEquals(Act.NONE, new FanHand(false, false).press(GREY, true));
    }

    /** Up and down again between two ticks. */
    @Test
    void aPressSoonerThanATickIsOneOfItsOwn() {
        final FanHand grey = new FanHand(false, false);
        assertEquals(Act.NONE, grey.press(GREY, false));
        grey.again();
        assertEquals(Act.PICK, grey.press(SEED, false));

        for (final boolean worked : new boolean[] {false, true}) {
            final FanHand held = new FanHand(true, worked);
            for (int i = 0; i < 8; i++) held.tick(true, SEED);
            held.again();
            assertEquals(Act.PICK, held.press(SEED, false), "whatever the one before it did in another fan");
        }

        final FanHand full = new FanHand(true, false);
        for (int i = 0; i < 20; i++) full.tick(true, CAP);
        full.again();
        assertFalse(full.ready(), "a bar is filled by one press");
        assertEquals(Act.NONE, full.press(CAP, false));
        assertEquals(Act.NONE, full.tick(false, CAP));

        final FanHand after = new FanHand(true, true);
        after.tick(true, CAP);
        after.again();
        after.press(CAP, false);
        for (int i = 0; i < 20; i++) after.tick(true, CAP);
        assertEquals(Act.PICK, after.tick(false, CAP), "the one before it is over");
    }
}
