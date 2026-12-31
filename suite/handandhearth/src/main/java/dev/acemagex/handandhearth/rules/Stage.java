package dev.acemagex.handandhearth.rules;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntToLongFunction;

/**
 * One stage of a process.
 *
 * @param goes which later stage it enters by itself, once its doses are right or too much
 * @param lift  what lifting it gives; the half-worked piece where nothing is said
 * @param shows as what it is seen whatever its doses; as it stands where nothing is said
 * @param falls what is left of work that is not done when its station is broken; the half-worked piece where nothing is said
 * @param drops whether what is done falls out beneath the station by itself
 * @param machines whether a machine may lift in it, or hands alone
 */
public record Stage<R>(String name, List<Dose> doses, Map<Fit, String> goes, Map<Fit, Lift<R>> lift, Optional<Fit> shows, Optional<R> falls, boolean drops, boolean machines) {

    public Stage(final String name, final List<Dose> doses, final Map<Fit, String> goes, final Map<Fit, Lift<R>> lift, final Optional<Fit> shows) {
        this(name, doses, goes, lift, shows, Optional.empty(), false, true);
    }

    public Stage(final String name, final List<Dose> doses, final Map<Fit, String> goes, final Map<Fit, Lift<R>> lift) {
        this(name, doses, goes, lift, Optional.empty());
    }

    public Stage {
        doses = List.copyOf(doses);
        goes = Map.copyOf(goes);
        lift = Map.copyOf(lift);
    }

    /** Too much if any dose is, else too little if any is, else right; the amounts in the doses' order. */
    public Fit fit(final IntToLongFunction amounts) {
        Fit all = Fit.RIGHT;
        for (int i = 0; i < doses.size(); i++) {
            final Fit one = doses.get(i).right().fit(amounts.applyAsLong(i));
            if (one == Fit.TOO_MUCH) return one;
            if (one == Fit.TOO_LITTLE) all = one;
        }
        return all;
    }

    public Fit fit(final Work work) {
        return fit(i -> work.dose(doses.get(i).name()));
    }

    /** Whether there is a right measure to it at all: a stage without one is as it is, never right nor too much. */
    public boolean measured() {
        return doses.stream().anyMatch(d -> !d.right().equals(Span.ALL));
    }

    /** Whether a hand gets the finished thing before the measure is full: then the stage is as good as it gets, and what goes on may spoil it. */
    public boolean readyEarly() {
        return lifted(Fit.TOO_LITTLE) instanceof Lift.Gives<R>;
    }

    /** Whether something it gives off finds no way out. */
    public boolean stuck(final Work work) {
        return doses.stream().anyMatch(d -> d.stuck(work.dose(d.name())));
    }

    /** As what it is seen when it stands so. */
    public Fit shown(final Fit fit) {
        return shows.orElse(fit);
    }

    public Lift<R> lifted(final Fit fit) {
        return lift.getOrDefault(fit, new Lift.Piece<>());
    }
}
