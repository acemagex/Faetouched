package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/**
 * A timed input ended ({@link TimedInputHandler#ended}), after every beat not yet resolved went to the owner as
 * NOT_PLAYED. The cases of {@link Why} are frozen. Since 0.7.0.
 */
public record TimedEnd(ServerPlayer player, TimedInput input, Why why) {

    public enum Why {
        /** Its owner stopped it ({@link TimedInput#stop()}). */
        STOPPED,
        /** Its counted beats ran out. */
        COUNTED_OUT,
        /** The activity that holds it ended. */
        OWNER_ENDED,
        /** The player logged out; if the activity is kept through logout, a new run starts at login. */
        LOGOUT
    }

    public TimedEnd {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(why, "why");
    }
}
