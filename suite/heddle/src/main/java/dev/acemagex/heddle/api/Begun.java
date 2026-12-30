package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * The answer to {@link Activities#begin}. The cases are frozen: a new one comes only with a new major version.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md).
 */
public sealed interface Begun {

    /** Begun; {@code paused} and {@code ended}: what it outranked. */
    record Started(Activity activity, List<Activity> paused, List<Activity> ended) implements Begun {
        public Started {
            Objects.requireNonNull(activity, "activity");
            paused = List.copyOf(paused);
            ended = List.copyOf(ended);
        }
    }

    /** That kind and key already runs; nothing changed. */
    record AlreadyRunning(Activity activity) implements Begun {
        public AlreadyRunning {
            Objects.requireNonNull(activity, "activity");
        }
    }

    /** Refused; {@code by}: what holds the claim, when that is the reason. */
    record Refused(Component reason, Optional<ActivityView> by) implements Begun {
        public Refused {
            Objects.requireNonNull(reason, "reason");
            Objects.requireNonNull(by, "by");
        }
    }
}
