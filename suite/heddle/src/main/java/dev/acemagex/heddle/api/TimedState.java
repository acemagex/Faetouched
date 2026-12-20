package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/** A timed input and its player, handed to {@link TimedInputHandler#engaged}. Since 0.7.0. */
public record TimedState(ServerPlayer player, TimedInput input) {

    public TimedState {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
    }
}
