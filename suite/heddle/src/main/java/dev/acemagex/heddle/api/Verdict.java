package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * A condition's answer: yes, or no with a reason the player can be shown.
 *
 * @param passed whether the condition holds
 * @param reason why not, as translatable text; present exactly when {@code passed} is false
 */
public record Verdict(boolean passed, Optional<Component> reason) {

    private static final Verdict YES = new Verdict(true, Optional.empty());

    public Verdict {
        Objects.requireNonNull(reason, "reason");
        if (!passed && reason.isEmpty()) throw new IllegalArgumentException("a no must carry a reason");
        if (passed && reason.isPresent()) throw new IllegalArgumentException("a yes carries no reason");
    }

    public static Verdict yes() {
        return YES;
    }

    public static Verdict no(final Component reason) {
        return new Verdict(false, Optional.of(Objects.requireNonNull(reason, "reason")));
    }

    /** Yes when {@code passed}, else no with the given reason. */
    public static Verdict of(final boolean passed, final Component reasonIfNot) {
        return passed ? YES : no(reasonIfNot);
    }
}
