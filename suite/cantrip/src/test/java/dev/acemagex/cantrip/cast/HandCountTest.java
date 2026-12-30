package dev.acemagex.cantrip.cast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.cast.HandCount.Guess;
import dev.acemagex.cantrip.cast.Messages.Answer;
import dev.acemagex.cantrip.cast.Messages.Charges;
import dev.acemagex.cantrip.cast.Messages.FaceCharges;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.cast.Messages.LoadoutView;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the client shows before and after the server's word (the sketch of 0.4.0, section 5), and its timings. */
class HandCountTest {

    private static final SpellShape LINE = new SpellShape(SpellShape.Kind.LINE, 24, 0, 0.5F, 0, 1, 0, false);

    private static FaceView face(final String spell, final int cooldown) {
        return new FaceView(Optional.of(ResourceLocation.parse(spell)), Optional.empty(), ResolvedSpell.Design.NO_GLYPH, 0xFFFFFF, LINE, cooldown, 10, Optional.empty());
    }

    /** Two spells, the second with a cooldown of 60, and an empty face. */
    private static HandCount hand(final int first, final int second) {
        final HandCount h = new HandCount();
        h.loadout(new LoadoutView(List.of(face("x:a", 0), face("x:b", 60), FaceView.EMPTY), 0));
        h.charges(counts(first, second, 0, 0), 0);
        return h;
    }

    private static Charges counts(final int first, final int second, final int secondReady, final int recovery) {
        return new Charges(List.of(new FaceCharges(first, 5, 0, -1), new FaceCharges(second, 5, secondReady, -1), new FaceCharges(0, 0, 0, -1)), recovery);
    }

    private static Guess fresh(final HandCount h, final int face, final long now) {
        return h.guess(face, now, true, 10, false);
    }

    @Test
    void aPressIsShownAtOnceAndCountedOnce() {
        final HandCount h = hand(5, 5);
        assertEquals(Guess.CAST, fresh(h, 0, 0));
        final int n = h.press(0, true, 0);
        assertEquals(4, h.current(0));
        assertEquals(10, h.recovery(0));
        assertEquals(Optional.empty(), h.answer(n, Answer.CAST, 2), "shown already");
        assertEquals(4, h.current(0), "between the answer and the count");
        h.charges(counts(4, 5, 0, 8), 2);
        assertEquals(4, h.current(0), "the server's count has it");
        assertEquals(8, h.recovery(2));
        assertEquals(3, h.recovery(7));
    }

    @Test
    void aRefusalPutsEverythingBack() {
        final HandCount h = hand(5, 5);
        final int n = h.press(1, true, 0);
        assertEquals(60, h.readyIn(1, 0));
        assertEquals(Optional.empty(), h.answer(n, Answer.CLAIMED, 3));
        assertEquals(5, h.current(1));
        assertEquals(0, h.readyIn(1, 3));
        assertEquals(0, h.recovery(3));
        assertEquals(Guess.CAST, fresh(h, 1, 3));
    }

    @Test
    void aRefusalLeavesAnotherPressStanding() {
        final HandCount h = hand(5, 5);
        final int a = h.press(0, true, 0);
        final int b = h.press(1, true, 1);
        h.answer(a, Answer.NO_PLACE, 2);
        assertEquals(5, h.current(0));
        assertEquals(4, h.current(1));
        assertTrue(h.recovery(2) > 0, "the other's recovery");
        h.answer(b, Answer.CAST, 3);
        assertEquals(4, h.current(1));
    }

    @Test
    void aCountFromBeforeAPressDoesNotHideIt() {
        final HandCount h = hand(5, 5);
        h.press(0, true, 0);
        h.charges(counts(5, 5, 0, 0), 1);
        assertEquals(4, h.current(0));
        assertTrue(h.recovery(1) > 0);
    }

    @Test
    void aKeptPressIsShownWhenItIsCastAndNotBefore() {
        final HandCount h = hand(5, 5);
        h.press(0, true, 0);
        assertEquals(Guess.KEEP, fresh(h, 1, 3));
        final int n = h.press(1, false, 3);
        assertEquals(5, h.current(1), "not cast yet");
        h.answer(n, Answer.KEPT, 4);
        assertTrue(h.keeps(1));
        assertEquals(Optional.of(1), h.answer(n, Answer.CAST, 10), "the server's word, and no new press");
        assertFalse(h.keeps(1));
        assertEquals(4, h.current(1));
        h.charges(counts(4, 4, 60, 10), 10);
        assertEquals(4, h.current(1));
        assertEquals(Optional.empty(), h.answer(n, Answer.CAST, 11), "told twice, shown once");
    }

    @Test
    void oneShownTooSoonIsNotShownAgain() {
        final HandCount h = hand(5, 5);
        final int n = h.press(0, true, 0);
        h.answer(n, Answer.KEPT, 2);
        assertEquals(5, h.current(0), "it waits, so nothing is spent");
        assertEquals(Optional.empty(), h.answer(n, Answer.CAST, 6));
        assertEquals(4, h.current(0));
    }

    @Test
    void aHeldButtonSendsOnlyNearTheEnd() {
        final HandCount h = hand(5, 5);
        h.press(0, true, 0);
        assertEquals(Guess.WAIT, h.guess(0, 4, false, 10, false));
        assertEquals(Guess.KEEP, h.guess(0, 4, true, 10, false), "a press is kept whenever it comes");
        assertEquals(Guess.KEEP, h.guess(0, 6, false, 10, false));
        assertEquals(Guess.CAST, h.guess(0, 10, false, 10, false));
    }

    @Test
    void whatStandsAgainstAPress() {
        final HandCount h = hand(0, 5);
        assertEquals(Guess.NO_CHARGE, fresh(h, 0, 0));
        assertEquals(Guess.CAST, h.guess(0, 0, true, 10, true), "in creative");
        assertEquals(Guess.NO_SPELL, fresh(h, 2, 0));
        assertEquals(Guess.NO_SPELL, fresh(h, 9, 0));
        h.charges(counts(0, 5, 11, 0), 0);
        assertEquals(Guess.COOLDOWN, fresh(h, 1, 0));
        assertEquals(Guess.KEEP, fresh(h, 1, 1), "its last ten ticks");
    }

    @Test
    void theWheelPassesEmptyFaces() {
        final HandCount h = hand(5, 5);
        assertEquals(1, h.next(0, 1));
        assertEquals(0, h.next(1, 1), "over the empty one");
        assertEquals(1, h.next(0, -1));
        assertEquals(3, new HandCount().next(3, 1), "no staff: it stays");
    }

    @Test
    void timingsGiveTheLeastTheMiddleAndTheMost() {
        final Timings t = new Timings();
        final long ms = 1_000_000;
        for (int i = 1; i <= 3; i++) {
            t.press(i, i * 1_000 * ms, true);
            t.answer(i, true, (i * 1_000 + i * 10) * ms);
            t.seen(Timings.What.HUD, (i * 1_000 + 5) * ms);
            t.seen(Timings.What.HUD, (i * 1_000 + 500) * ms);
        }
        assertEquals(List.of(10, 20, 30), t.of(Timings.What.ANSWER));
        assertEquals(List.of(5, 5, 5), t.of(Timings.What.HUD), "the first frame, not a later one");
        assertEquals(List.of(), t.of(Timings.What.HURT));
        assertTrue(t.waits(Timings.What.HURT, 3_100 * ms));
        assertFalse(t.waits(Timings.What.HURT, 3_200 * ms), "a hurt so long after the answer is another's");
        for (int i = 0; i < 60; i++) t.press(100 + i, 10_000 * ms, true);
        assertEquals(50, t.count());
    }

    @Test
    void aHurtIsItsOwnPresssAndAPressThatWaitedIsNotTimed() {
        final Timings t = new Timings();
        final long ms = 1_000_000;
        t.press(1, 0, true);
        t.press(2, 100 * ms, true);
        t.answer(1, true, 120 * ms);
        t.hurt(130 * ms);
        assertEquals(List.of(130, 130, 130), t.of(Timings.What.HURT), "the first press's, though another came since");
        t.press(3, 1_000 * ms, true);
        t.answer(3, false, 1_020 * ms);
        assertEquals(2, t.count(), "kept or refused: no cast");
        final Timings bolt = new Timings();
        bolt.press(1, 0, false);
        bolt.hurt(300 * ms);
        assertEquals(List.of(), bolt.of(Timings.What.HURT), "a flight is no delay");
    }

    @Test
    void aPressThatIsNeverAnsweredIsLetGo() {
        final HandCount h = hand(1, 5);
        h.press(0, true, 0);
        assertEquals(0, h.current(0));
        h.lapse(HandCount.LOST);
        assertEquals(0, h.current(0), "not yet");
        h.lapse(HandCount.LOST + 1);
        assertEquals(1, h.current(0));
        assertEquals(Guess.CAST, fresh(h, 0, HandCount.LOST + 1));
        final int n = h.press(0, false, 200);
        h.answer(n, Answer.KEPT, 201);
        h.lapse(200 + HandCount.LOST + 1);
        assertTrue(h.keeps(0), "one the server keeps may wait longer");
        h.lapse(200 + HandCount.KEPT_LOST + 1);
        assertFalse(h.keeps(0));
    }

    @Test
    void aChargeAboutToComeLetsThePressGoToTheServer() {
        final HandCount h = new HandCount();
        h.loadout(new LoadoutView(List.of(face("x:a", 0)), 0));
        h.charges(new Charges(List.of(new FaceCharges(0, 5, 0, 100)), 0), 0);
        assertEquals(Guess.NO_CHARGE, fresh(h, 0, 50));
        assertEquals(Guess.KEEP, fresh(h, 0, 99), "sent, and not shown: there is nothing to cast yet");
        assertEquals(Guess.WAIT, h.guess(0, 99, false, 10, false), "a button held down waits for the count");
        h.charges(new Charges(List.of(new FaceCharges(0, 5, 0, 6)), 8), 200);
        assertEquals(Guess.KEEP, fresh(h, 0, 200), "the charge comes before the recovery is over");
        h.charges(new Charges(List.of(new FaceCharges(0, 5, 0, 12)), 8), 300);
        assertEquals(Guess.NO_CHARGE, fresh(h, 0, 300), "and here after it");
    }

    @Test
    void nobodyGoesBeforeAPressThatWaits() {
        final HandCount h = hand(5, 5);
        h.press(0, true, 0);
        final int n = h.press(1, false, 5);
        h.answer(n, Answer.KEPT, 6);
        assertEquals(0, h.recovery(10), "the bar is over here, the server's word still under way");
        assertEquals(Guess.KEEP, fresh(h, 0, 10));
        assertEquals(Guess.WAIT, h.guess(1, 10, false, 10, false), "a button held down sends nothing beside it");
        h.answer(n, Answer.CAST, 12);
        assertEquals(Guess.CAST, fresh(h, 0, 22));
    }
}
