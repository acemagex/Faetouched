package dev.acemagex.handandhearth.rules;

import java.util.List;
import java.util.Optional;

/**
 * An amount that gathers in a slot during a stage. It never falls under 0.
 *
 * @param eats    the pool it takes what it gains from
 * @param right   its window: under it is too little, over it too much
 * @param most    where it stops
 * @param carries whether it goes on from what the dose of its name had in the stage before
 */
public record Dose(String name, List<Gain> gains, Optional<String> eats, Span right, long most, boolean carries) {

    public Dose {
        gains = List.copyOf(gains);
    }

    /** Where it stops now: at its most, or halfway through its window where nothing may spoil, unless it was past that already. */
    long stops(final long amount, final boolean kept) {
        return kept && right.max() < most ? Math.max(amount, right.middle()) : most;
    }
}
