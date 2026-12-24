package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.handandhearth.rules.Hands.Lifted;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** What a hand does at a station: nothing is lost, nothing is made twice, and nothing is put where something is. */
class HandsTest {

    private static final Dose TIME = new Dose("time", List.of(new Gain(1, List.of(), Optional.empty())), Optional.empty(), new Span(10, 20), 30, false);
    private static final Process<String> P = new Process<>(Amount.NEVER, true, false, List.of(new Stage<>("on", List.of(TIME), Map.of(),
            Map.of(Fit.TOO_LITTLE, new Lift.Refused<>(), Fit.RIGHT, new Lift.Gives<>("good", Optional.of("on")), Fit.TOO_MUCH, new Lift.Gives<>("bad", Optional.empty()))),
            new Stage<>("off", List.of(), Map.of(), Map.of())));
    private static final Pool POOL = new Pool(100, 0);
    private static final Engine<String> ENGINE = new Engine<>(new Station(Map.of(), Map.of(), Map.of("leaves", POOL)), Map.of("test:p", P));
    private static final State EMPTY = new State("game", 0, 0, 0, Map.of(), Map.of(), Map.of(), List.of(Optional.empty(), Optional.empty()));

    private static State with(final Work work) {
        return Hands.put(EMPTY, 0, work);
    }

    private static Work on(final long time) {
        return new Work("test:p", "on", Map.of("time", time));
    }

    @Test
    void whatLiftingGivesGoesByTheWindow() {
        final Lifted.Nothing<String> early = (Lifted.Nothing<String>) Hands.lift(ENGINE, with(on(9)), 0);
        assertTrue(early.refused());
        assertEquals(with(on(9)), early.after());

        final Lifted.Thing<String> right = (Lifted.Thing<String>) Hands.lift(ENGINE, with(on(20)), 0);
        assertEquals("good", right.thing());
        assertEquals(on(20), right.ended());
        assertEquals(Fit.RIGHT, right.fit());
        assertEquals(new Work("test:p", "on", Map.of()), right.after().slots().getFirst().orElseThrow());

        final Lifted.Thing<String> late = (Lifted.Thing<String>) Hands.lift(ENGINE, with(on(21)), 0);
        assertEquals("bad", late.thing());
        assertEquals(EMPTY, late.after());
    }

    @Test
    void aPieceRemembersAndAnUnknownOneComesOffWhole() {
        final Work off = new Work("test:p", "off", Map.of());
        for (final Work w : List.of(off, new Work("test:gone", "x", Map.of("time", 3L)), new Work("test:p", "gone", Map.of("time", 3L)))) {
            final Lifted.Piece<String> piece = (Lifted.Piece<String>) Hands.lift(ENGINE, with(w), 0);
            assertEquals(w, piece.piece());
            assertEquals(EMPTY, piece.after());
            assertEquals(with(w), Hands.put(piece.after(), 0, piece.piece()));
        }
    }

    @Test
    void anEmptySlotGivesNothingAndAFullOneTakesNothing() {
        assertTrue(Hands.lift(ENGINE, EMPTY, 1) instanceof Lifted.Nothing<String> n && !n.refused());
        assertThrows(IllegalStateException.class, () -> Hands.put(with(on(1)), 0, on(2)));
        assertEquals("on", Hands.put(EMPTY, 1, "test:p", P).slots().get(1).orElseThrow().stage());
    }

    @Test
    void aPoolTakesWhatFits() {
        final Hands.Filled some = Hands.fill(EMPTY, "leaves", POOL, 70);
        assertEquals(70, some.took());
        final Hands.Filled full = Hands.fill(some.after(), "leaves", POOL, 70);
        assertEquals(30, full.took());
        assertEquals(100L, full.after().pools().get("leaves"));
        assertEquals(0, Hands.fill(full.after(), "leaves", POOL, 5).took());
        assertEquals(0, Hands.fill(some.after(), "leaves", POOL, -5).took());
        // a file that lets it hold less than it has takes nothing away
        final Hands.Filled over = Hands.fill(full.after(), "leaves", new Pool(50, 0), 5);
        assertEquals(0, over.took());
        assertEquals(100L, over.after().pools().get("leaves"));
    }

    @Test
    void whatNobodyCouldReadStaysAsItWas() {
        final State lit = EMPTY.seeing(Map.of("sun", 15L, "rain", 1L));
        assertEquals(Map.of("sun", 4L, "rain", 1L), lit.seeing(Map.of("sun", 4L)).seen());
        assertEquals(lit, lit.seeing(Map.of()));
    }

    @Test
    void aDoseIsAddedToAndTakenFromWithinItsBounds() {
        final State s = with(on(15));
        assertEquals(with(on(18)), Hands.add(ENGINE, s, 0, "time", 3));
        assertEquals(with(on(30)), Hands.add(ENGINE, s, 0, "time", 99));
        assertEquals(with(on(0)), Hands.add(ENGINE, s, 0, "time", -99));
        assertSame(s, Hands.add(ENGINE, s, 0, "other", 3));
        assertSame(s, Hands.add(ENGINE, s, 1, "time", 3));
    }
}
