package dev.acemagex.handandhearth.rules;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** What a hand does at a station, each act on a state already run up to now. No act turns a stage: the next tick does. */
public final class Hands {

    /** What came off a slot, and the station after. */
    public sealed interface Lifted<R> {

        State after();

        /** The slot is empty, or its work cannot be taken now. */
        record Nothing<R>(State after, boolean refused) implements Lifted<R> {
        }

        /** The half-worked piece, or one the station's data does not know. */
        record Piece<R>(State after, Work piece) implements Lifted<R> {
        }

        /** A thing made of it, with the doses it ended on and how they stood. */
        record Thing<R>(State after, R thing, Work ended, Fit fit) implements Lifted<R> {
        }
    }

    /** A pool after filling, and how much went in. */
    public record Filled(State after, long took) {
    }

    private Hands() {
    }

    /** Lays new work in an empty slot, at its first stage. */
    public static <R> State put(final State state, final int slot, final String id, final Process<R> process) {
        return put(state, slot, new Work(id, process.stages().getFirst().name(), Map.of()));
    }

    /** Lays a half-worked piece in an empty slot; it goes on from where it was. */
    public static State put(final State state, final int slot, final Work piece) {
        if (state.slots().get(slot).isPresent()) throw new IllegalStateException("slot " + slot + " is not empty");
        return state.with(slot, Optional.of(piece));
    }

    /** Takes the work out of a slot, however it stands. */
    public static State off(final State state, final int slot) {
        return state.with(slot, Optional.empty());
    }

    public static <R> Lifted<R> lift(final Engine<R> engine, final State state, final int slot) {
        final Work work = state.slots().get(slot).orElse(null);
        if (work == null) return new Lifted.Nothing<>(state, false);
        final State empty = state.with(slot, Optional.empty());
        final Stage<R> stage = engine.stage(work).orElse(null);
        if (stage == null) return new Lifted.Piece<>(empty, work);
        final Fit fit = stage.fit(work);
        return switch (stage.lifted(fit)) {
            case Lift.Piece<R> p -> new Lifted.Piece<>(empty, work);
            case Lift.Refused<R> r -> new Lifted.Nothing<>(state, true);
            case Lift.Gives<R> g -> new Lifted.Thing<>(g.then().map(then -> state.with(slot, Optional.of(new Work(work.process(), then, Map.of())))).orElse(empty), g.thing(), work, fit);
        };
    }

    /** Fills a pool as far as it holds. */
    public static Filled fill(final State state, final String name, final Pool pool, final long amount) {
        final long had = state.pools().getOrDefault(name, 0L);
        final long took = Math.max(0, Math.min(amount, pool.holds() - had));
        final Map<String, Long> pools = new HashMap<>(state.pools());
        pools.put(name, had + took);
        return new Filled(state.with(pools), took);
    }

    /** Adds to a dose, or takes from it with less than 0; nothing where the slot has no such dose. */
    public static <R> State add(final Engine<R> engine, final State state, final int slot, final String dose, final long amount) {
        final Work work = state.slots().get(slot).orElse(null);
        if (work == null) return state;
        final Dose d = engine.stage(work).flatMap(s -> s.doses().stream().filter(o -> o.name().equals(dose)).findFirst()).orElse(null);
        if (d == null) return state;
        final Map<String, Long> doses = new HashMap<>(work.doses());
        doses.put(dose, Amount.held(work.dose(dose) + amount, 0, d.most()));
        return state.with(slot, Optional.of(new Work(work.process(), work.stage(), doses)));
    }
}
