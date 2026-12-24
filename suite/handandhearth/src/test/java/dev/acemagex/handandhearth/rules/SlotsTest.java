package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mojang.serialization.JsonOps;
import dev.acemagex.handandhearth.data.Saved;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Slots beside one another, with gaps between them: a stack's layers, a surface's places. */
class SlotsTest {

    private static final Process<String> DRIES = new Process<>(Amount.NEVER, true, false, List.of(
            new Stage<>("wet", List.of(new Dose("dry", List.of(new Gain(1000, List.of(), Optional.empty())), Optional.empty(), new Span(10_000, Amount.MOST), Amount.MOST, false)),
                    Map.of(Fit.RIGHT, "dry"), Map.of()),
            new Stage<>("dry", List.of(), Map.of(), Map.of(Fit.RIGHT, new Lift.Gives<>("hay", Optional.empty())))));
    private static final Engine<String> ENGINE = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("t:dries", DRIES));

    private static State empty(final int slots) {
        return new State("game", 0, 0, 0, Map.of(), Map.of(), Map.of(), Collections.nCopies(slots, Optional.empty()));
    }

    private static Work wet() {
        return new Work("t:dries", "wet", Map.of());
    }

    private static State run(final State s, final long ticks) {
        return ENGINE.run(s, ticks, false).state();
    }

    @Test
    void eachHasItsOwnTime() {
        State s = run(Hands.put(empty(3), 0, wet()), 4);
        s = run(Hands.put(s, 2, wet()), 6);
        assertEquals("dry", s.slots().get(0).orElseThrow().stage());
        assertEquals(Optional.empty(), s.slots().get(1));
        assertEquals(6000, s.slots().get(2).orElseThrow().dose("dry"));
        assertEquals("hay", assertInstanceOf(Lifted.Thing.class, Hands.lift(ENGINE, s, 0)).thing());
        assertInstanceOf(Lifted.Piece.class, Hands.lift(ENGINE, s, 2));
    }

    @Test
    void aSaveWhosePartsDoNotAgreeIsPutRight() {
        final State s = Hands.put(Hands.put(empty(2), 0, wet()), 1, wet());
        assertSame(s, s.resized(2));
        assertEquals(List.of(Optional.of(wet())), s.resized(1).slots());
        assertEquals(List.of(Optional.of(wet()), Optional.of(wet()), Optional.empty()), s.resized(3).slots());
    }

    @Test
    void whatIsEmptyIsSavedToo() {
        for (final State s : List.of(empty(0), empty(8), Hands.put(empty(8), 5, wet()))) {
            assertEquals(s, Saved.STATE.parse(JsonOps.INSTANCE, Saved.STATE.encodeStart(JsonOps.INSTANCE, s).getOrThrow()).getOrThrow());
        }
    }

    @Test
    void aStageMayBeSeenAsSomethingElse() {
        final Stage<String> plain = new Stage<>("a", List.of(), Map.of(), Map.of());
        final Stage<String> spoilt = new Stage<>("b", List.of(), Map.of(), Map.of(), Optional.of(Fit.TOO_MUCH));
        assertEquals(Fit.RIGHT, plain.shown(Fit.RIGHT));
        assertEquals(Fit.TOO_MUCH, spoilt.shown(Fit.RIGHT));
    }
}
