package dev.acemagex.handandhearth.rules;

import java.util.Optional;

/** What a hand gets that lifts the work out of its slot. */
public sealed interface Lift<R> {

    /** The half-worked piece, which remembers its stage and its doses. */
    record Piece<R>() implements Lift<R> {
    }

    /** Nothing: it cannot be taken now. */
    record Refused<R>() implements Lift<R> {
    }

    /**
     * A thing made of it.
     *
     * @param then the stage the slot starts over from; without one the slot is empty after
     */
    record Gives<R>(R thing, Optional<String> then) implements Lift<R> {
    }
}
