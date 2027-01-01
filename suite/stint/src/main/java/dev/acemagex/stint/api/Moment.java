package dev.acemagex.stint.api;

import java.util.Objects;
import net.minecraft.network.chat.Component;

/**
 * Whether a recorded act can be done now and come to what it came to for the player ({@link StepType#moment}, 0.32.0). A craft in which
 * time decides answers by the outcome that the act was recorded with, never by the time the player took.
 */
public sealed interface Moment {

    Moment NOW = new Now();
    Moment NOT_YET = new NotYet();

    /** It will never come again: the worker stops, leaves the piece as it is and shows that something is wrong. {@code why}: for operators. */
    static Moment never(final Component why) {
        return new Never(why);
    }

    record Now() implements Moment { }

    /** The worker stands there and asks again each tick. What comes after the act waits with it. */
    record NotYet() implements Moment { }

    record Never(Component why) implements Moment {
        public Never {
            Objects.requireNonNull(why, "why");
        }
    }
}
