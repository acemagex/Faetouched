package dev.acemagex.stint.run;

import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.record.Rec;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Whether a stint begins at all (0.21.0). Its open steps are asked before anything is: before the player holds the target, a
 * record is kept or anyone is told. Before 0.21.0 a stint whose first step refused was begun all the same, and the player it
 * refused held the target. Plain, so it is tested with no game.
 */
final class Begins {

    private Begins() {
    }

    /** Why no step begins, when every open one refuses: the last one's reason, as the player would have read it. Empty when one begins. */
    static <T> Optional<T> refusal(final Collection<Optional<T>> open) {
        Optional<T> last = Optional.empty();
        for (final Optional<T> no : open) {
            if (no.isEmpty()) return Optional.empty();
            last = no;
        }
        return last;
    }

    /**
     * What a step said before the stint began ({@code asked}), or empty when it must be asked: it stands only until the first
     * step begins, since what that one drew can be what the next one needs.
     */
    static <A> Optional<A> stands(final Rec r, final Map<Integer, A> asked, final int step) {
        return untouched(r) ? Optional.ofNullable(asked.get(step)) : Optional.empty();
    }

    /** The open steps of a stint that did not begin are open no longer: their time does not run while nobody plays. */
    static void close(final Rec r) {
        for (final Rec.Step s : r.steps) {
            s.opened = OptionalLong.empty();
            s.deadline = OptionalLong.empty();
        }
    }

    /** Whether nothing on a record has begun or ended yet. */
    static boolean untouched(final Rec r) {
        return r.steps.stream().allMatch(s -> s.state == StepState.PENDING && !Engine.begun(s));
    }
}
