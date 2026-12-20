package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;

/** A timed input and the client player, handed to a {@link TimedInputClientHandler}. Since 0.7.0. */
public record ClientTimedState(LocalPlayer player, ClientTimedInput input) {

    public ClientTimedState {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
    }
}
