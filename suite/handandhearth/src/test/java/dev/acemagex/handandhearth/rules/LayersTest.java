package dev.acemagex.handandhearth.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.mojang.serialization.JsonOps;
import dev.acemagex.handandhearth.data.Saved;
import dev.acemagex.handandhearth.rules.Hands.Lifted;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** A stack's slots are its layers: the state grows and shrinks at the top. */
class LayersTest {

    private static final long NEVER = Amount.NEVER;
    private static final Process<String> DRIES = new Process<>(NEVER, true, false, List.of(
            new Stage<>("wet", List.of(new Dose("dry", List.of(new Gain(1000, List.of(), Optional.empty())), Optional.empty(), new Span(10_000, Amount.MOST), Amount.MOST, false)),
                    Map.of(Fit.RIGHT, "dry"), Map.of()),
            new Stage<>("dry", List.of(), Map.of(), Map.of(Fit.RIGHT, new Lift.Gives<>("hay", Optional.empty())))));
    private static final Engine<String> ENGINE = new Engine<>(new Station(Map.of(), Map.of(), Map.of()), Map.of("t:dries", DRIES));

    private static State empty() {
        return new State("game", 0, 0, 0, Map.of(), Map.of(), Map.of(), List.of());
    }

    private static Work wet() {
        return new Work("t:dries", "wet", Map.of());
    }

    private static State run(final State s, final long ticks) {
        return ENGINE.run(s, ticks, false).state();
    }

    @Test
    void eachLayerHasItsOwnTime() {
        State s = run(empty().more(wet()), 4);
        s = run(s.more(wet()), 6);
        assertEquals("dry", s.slots().get(0).orElseThrow().stage());
        assertEquals(6000, s.slots().get(1).orElseThrow().dose("dry"));
    }

    @Test
    void theTopIsTheLastSlot() {
        State s = run(empty().more(wet()), 10).more(wet());
        final Lifted.Piece<String> top = assertInstanceOf(Lifted.Piece.class, Hands.lift(ENGINE, s, 1));
        s = top.after().fewer();
        assertEquals(1, s.slots().size());
        assertEquals("hay", assertInstanceOf(Lifted.Thing.class, Hands.lift(ENGINE, s, 0)).thing());
    }

    /** An act has somebody at it, whatever stood still before. */
    @Test
    void layingAndLiftingEndTheTimeAlone() {
        final State alone = new State("game", 0, 0, 500, Map.of(), Map.of(), Map.of(), List.of(Optional.of(wet())));
        assertEquals(0, alone.more(wet()).alone());
        assertEquals(0, alone.fewer().alone());
        assertEquals(500, alone.resized(3).alone());
    }

    @Test
    void aSaveWhosePartsDoNotAgreeIsPutRight() {
        final State s = empty().more(wet()).more(wet());
        assertSame(s, s.resized(2));
        assertEquals(List.of(Optional.of(wet())), s.resized(1).slots());
        assertEquals(List.of(Optional.of(wet()), Optional.of(wet()), Optional.empty()), s.resized(3).slots());
    }

    @Test
    void aStackOfNoLayersIsSavedToo() {
        for (final State s : List.of(empty(), empty().more(wet()))) {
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
