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
 * @param airs    what it is, if it is given off, by a name that means nothing here: what gathers leaves the station whenever there is a way out
 */
public record Dose(String name, List<Gain> gains, Optional<String> eats, Span right, long most, boolean carries, Optional<String> airs) {

    public Dose(final String name, final List<Gain> gains, final Optional<String> eats, final Span right, final long most, final boolean carries) {
        this(name, gains, eats, right, most, carries, Optional.empty());
    }

    public Dose {
        gains = List.copyOf(gains);
    }

    /** The least it can gain in one tick, which is the least it can eat; 0 where it gains nothing. */
    public long bite() {
        return gains.stream().mapToLong(Gain::add).filter(a -> a > 0).min().orElse(0);
    }

    /** Whether so much of it says that it is given off and finds no way out: over halfway through what may gather. */
    public boolean stuck(final long amount) {
        return airs.isPresent() && amount > right.middle();
    }

    /** Where it stops now: at its most, or halfway through its window where nothing may spoil, unless it was past that already. */
    long stops(final long amount, final boolean kept) {
        return kept && right.max() < most ? Math.max(amount, right.middle()) : most;
    }
}
