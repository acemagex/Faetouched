package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        final FanHand h = new FanHand(true);
        hold(h, null, 5);
        hold(h, SEED, 1);
        assertEquals(Act.PICK, h.tick(false, SEED));
    }

    @Test
    void lettingGoOnNothingClosesIt() {
        assertEquals(Act.CLOSE, new FanHand(true).tick(false, null));
    }

    @Test
    void readingAPriceWithTheButtonDownNeverBuys() {
        final FanHand h = new FanHand(true);
        hold(h, CAP, 100);
        assertTrue(h.ready());
        hold(h, SEED, 1);   // looked away: the bar is empty
        hold(h, CAP, 3);
        assertEquals(Act.NONE, h.tick(false, CAP), "let go early");
    }

    @Test
    void aFullBarIsPickedByLettingGo() {
        final FanHand h = new FanHand(true);
        hold(h, CAP, 6);
        assertEquals(1, h.bar(0));
        assertEquals(Act.PICK, h.tick(false, CAP));
    }

    @Test
    void theRepeatsOfAButtonThatIsDownAreNoClicks() {
        final FanHand h = new FanHand(true);
        assertEquals(Act.NONE, h.press(SEED));
        assertEquals(Act.NONE, h.press(null));
    }

    @Test
    void aGreyChoiceIsNotPickedAndTheFanStaysToBeRead() {
        final FanHand h = new FanHand(true);
        hold(h, GREY, 2);
        assertEquals(Act.NONE, h.tick(false, GREY));
        assertEquals(Act.PICK, h.press(SEED), "from then on a click picks");
    }

    // ---- it opened with the button up

    @Test
    void aClickPicksAtOnce() {
        final FanHand h = new FanHand(false);
        assertEquals(Act.NONE, h.tick(false, SEED));
        assertEquals(Act.PICK, h.press(SEED));
    }

    @Test
    void aClickOnNothingClosesItAndOneOnGreyDoesNothing() {
        assertEquals(Act.CLOSE, new FanHand(false).press(null));
        assertEquals(Act.NONE, new FanHand(false).press(GREY));
    }

    @Test
    void aClickIsTooShortForAHold() {
        final FanHand h = new FanHand(false);
        assertEquals(Act.NONE, h.press(CAP));
        hold(h, CAP, 2);
        assertEquals(Act.NONE, h.tick(false, CAP));
        assertEquals(Act.NONE, h.press(CAP));
        hold(h, CAP, 6);
        assertEquals(Act.PICK, h.tick(false, CAP));
    }

    @Test
    void aPressThatSlidesOffPicksNothing() {
        final FanHand h = new FanHand(false);
        assertEquals(Act.NONE, h.press(CAP));
        hold(h, CAP, 6);
        assertEquals(Act.NONE, h.tick(false, SEED));
        assertEquals(-1, h.bar(0));
    }

    @Test
    void anotherOfferUnderTheSameNameEmptiesTheBar() {
        final FanHand h = new FanHand(true);
        hold(h, CAP, 6);
        hold(h, new Under("cap", 4, false, 5), 1);
        assertEquals(0, h.bar(0));
    }
}
