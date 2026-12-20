package dev.acemagex.stint.api;

import java.util.Objects;
import net.minecraft.network.chat.Component;

/** What {@link Stints#act} did. */
public sealed interface ActResult {

    /** The act reached the step type. */
    record Taken() implements ActResult { }

    /** Refused before reaching it: the player holds no session on the target, the step is not open, or the act is not the step's type. */
    record Refused(Component reason) implements ActResult {
        public Refused {
            Objects.requireNonNull(reason, "reason");
        }
    }
}
