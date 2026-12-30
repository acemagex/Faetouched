package dev.acemagex.cantrip.cast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.cast.HandCount.Guess;
import dev.acemagex.cantrip.cast.Messages.Answer;
import dev.acemagex.cantrip.cast.Messages.Charges;
import dev.acemagex.cantrip.cast.Messages.FaceCharges;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.cast.Messages.Hold;
import dev.acemagex.cantrip.cast.Messages.LoadoutView;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the client shows of a held spell (the sketch of 0.5.0, section 7), and which presses a release lets go. */
class HeldCountTest {

    private static final int WINDUP = 0;
    private static final int STREAM = 1;
    private static final int QUICK = 2;

    private static FaceView face(final String spell, final Hold hold) {
        return new FaceView(Optional.of(ResourceLocation.parse(spell)), Optional.empty(), ResolvedSpell.Design.NO_GLYPH, 0xFFFFFF,
                new SpellShape(SpellShape.Kind.LINE, 24, 0, 0.5F, 0, 1, 0, false), 0, 10, Optional.ofNullable(hold));
    }

    private static final LoadoutView STAFF = new LoadoutView(List.of(face("x:slow", new Hold(false, 130, 0)), face("x:jet", new Hold(true, 60, 10)), face("x:quick", null)), 0);

    private static HandCount hand() {
        final HandCount h = new HandCount();
        h.loadout(STAFF);
        h.charges(counts(5, 0), 0);
        return h;
    }

    private static Charges counts(final int stream, final int recovery) {
        return new Charges(List.of(new FaceCharges(5, 5, 0, -1), new FaceCharges(stream, 5, 0, -1), new FaceCharges(5, 5, 0, -1)), recovery);
    }

    /** Presses a held face as the client does: the bar at once, and a wind-up's press not shown as a cast. */
    private static int begin(final HandCount h, final int face, final long now) {
        final int n = h.press(face, face == STREAM, now);
        h.hold(n, face, now);
        return n;
    }

    @Test
    void whileOneIsHeldAnotherKeyShowsNothing() {
        for (final int face : new int[] {WINDUP, STREAM}) {
            final HandCount h = hand();
            final int n = begin(h, face, 0);
            h.answer(n, Answer.CHANNEL, 2);
            // Past the recovery the face itself has: the server keeps this press until the held one is over.
            assertEquals(Guess.KEEP, h.guess(QUICK, 30, true, 10, false), "face " + face);
            assertEquals(Guess.WAIT, h.guess(QUICK, 30, false, 10, false));
            assertEquals(Guess.WAIT, h.guess(face, 30, true, 10, false), "and its own key adds nothing");
        }
    }

    @Test
    void theLongestHoldIsNotTakenForLost() {
        final HandCount h = new HandCount();
        h.loadout(new LoadoutView(List.of(face("x:slow", new Hold(false, Integer.MAX_VALUE, 0))), 0));
        h.charges(new Charges(List.of(new FaceCharges(5, 5, 0, -1)), 0), 0);
        h.answer(begin(h, 0, 0), Answer.CHANNEL, 2);
        h.lapse(HandCount.LOST + 1);
        assertTrue(h.bar().isPresent());
    }

    @Test
    void aWindUpTakesItsChargeWhenItGoesOff() {
        final HandCount h = hand();
        final int n = begin(h, WINDUP, 0);
        assertEquals(5, h.current(WINDUP));
        assertEquals(Optional.empty(), h.answer(n, Answer.CHANNEL, 2), "nothing to show yet");
        assertEquals(5, h.current(WINDUP));
        assertTrue(h.bar().isPresent());
        assertEquals(Optional.of(WINDUP), h.answer(n, Answer.CAST, 130), "now its cast is shown");
        assertEquals(4, h.current(WINDUP));
        assertFalse(h.bar().isPresent());
    }

    @Test
    void aStreamsChargeGoesOnceAndItsBarRunsOn() {
        final HandCount h = hand();
        final int n = begin(h, STREAM, 0);
        assertEquals(4, h.current(STREAM));
        assertEquals(Optional.empty(), h.answer(n, Answer.CHANNEL, 2), "shown at the press");
        h.charges(counts(4, 68), 2);
        assertEquals(4, h.current(STREAM), "the server's count has it: it is not taken twice");
        assertTrue(h.bar().isPresent(), "its press is counted and gone, and the spell is still held");
        h.charges(counts(4, 10), 30);
        assertEquals(10, h.recovery(30), "a count that comes meanwhile does not begin its recovery again");
        h.answer(n, Answer.ENDED, 40);
        assertFalse(h.bar().isPresent());
        assertEquals(4, h.current(STREAM));
    }

    @Test
    void aStreamThatWaitedItsTurnIsShownWhenItBegins() {
        final HandCount h = hand();
        h.press(QUICK, true, 0);
        final int n = h.press(STREAM, false, 1);
        h.answer(n, Answer.KEPT, 2);
        assertFalse(h.bar().isPresent());
        assertEquals(Optional.of(STREAM), h.answer(n, Answer.CHANNEL, 10));
        assertEquals(10, h.bar().orElseThrow().since());
    }

    @Test
    void theServersWordDoesNotBeginTheBarAgain() {
        final HandCount h = hand();
        final int n = begin(h, WINDUP, 0);
        h.answer(n, Answer.CHANNEL, 6);
        assertEquals(0, h.bar().orElseThrow().since());
        assertEquals(0.5F, h.bar().orElseThrow().gone(65));
        assertEquals(1F, h.bar().orElseThrow().gone(500));
    }

    @Test
    void aLongWindUpDoesNotLapse() {
        final HandCount h = hand();
        final int n = begin(h, WINDUP, 0);
        for (long t = 1; t <= 130; t++) h.lapse(t);
        assertEquals(WINDUP, h.faceOf(n), "a press with no answer is let go after 100 ticks, but not one being held");
        for (long t = 131; t <= 230; t++) h.lapse(t);
        assertTrue(h.bar().isPresent());
        h.lapse(231);
        assertEquals(-1, h.faceOf(n), "100 ticks past its end no word will come");
        assertFalse(h.bar().isPresent(), "and its player walks at their own pace again");
    }

    @Test
    void aRefusalEndsTheBarBegunAtThePress() {
        final HandCount h = hand();
        final int n = begin(h, STREAM, 0);
        h.answer(n, Answer.CLAIMED, 2);
        assertFalse(h.bar().isPresent());
        assertEquals(5, h.current(STREAM));
    }

    @Test
    void howAFaceIsHeldComesThroughTheWire() {
        final ByteBuf b = Unpooled.buffer();
        LoadoutView.CODEC.encode(b, STAFF);
        assertEquals(STAFF, LoadoutView.CODEC.decode(b));
        Messages.ReleaseRequest.CODEC.encode(b, new Messages.ReleaseRequest(300));
        assertEquals(new Messages.ReleaseRequest(300), Messages.ReleaseRequest.CODEC.decode(b));
        Messages.CastAnswer.CODEC.encode(b, new Messages.CastAnswer(7, Answer.ENDED, 1, 0));
        assertEquals(new Messages.CastAnswer(7, Answer.ENDED, 1, 0), Messages.CastAnswer.CODEC.decode(b));
    }

    @Test
    void oneKeptPressIsLetGoAndTheRestKeepTheirPlaces() {
        final KeptPresses<String> kept = new KeptPresses<>();
        kept.keep(0, "a");
        kept.keep(1, "b");
        kept.keep(2, "c");
        assertEquals(Optional.of("b"), kept.drop("b"::equals));
        assertEquals(Optional.empty(), kept.drop("b"::equals));
        final List<String> left = new ArrayList<>(kept.clear());
        assertEquals(List.of("a", "c"), left);
    }
}
