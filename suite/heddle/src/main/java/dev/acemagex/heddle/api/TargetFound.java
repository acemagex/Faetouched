package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.network.chat.Component;

/**
 * What {@link TargetSpec#find} answers. The cases are frozen.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public sealed interface TargetFound {
    /** A target. */
    record Found(Target target) implements TargetFound {
        public Found {
            Objects.requireNonNull(target, "target");
        }
    }

    /** This spec's, but not now ("too large", "move closer"), with a reason the player can be shown. */
    record Refused(Component reason) implements TargetFound {
        public Refused {
            Objects.requireNonNull(reason, "reason");
        }
    }

    /** Not this spec's at all (another block, another entity): the caller may try another spec. */
    record NotThis() implements TargetFound { }
}
