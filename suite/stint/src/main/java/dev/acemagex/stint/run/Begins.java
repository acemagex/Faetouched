package dev.acemagex.stint.run;

import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.record.Rec;
import java.util.Collection;
import java.util.Optional;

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

    /** Whether nothing on a record has begun or ended yet. */
    static boolean untouched(final Rec r) {
        return r.steps.stream().allMatch(s -> s.state == StepState.PENDING && !Engine.begun(s));
    }
}
