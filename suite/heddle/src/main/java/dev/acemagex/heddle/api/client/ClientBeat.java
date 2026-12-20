package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;

/** A beat passing on the client ({@link TimedInputClientHandler#beat}): the quiet beat sound's moment. Since 0.7.0. */
public record ClientBeat(LocalPlayer player, ClientTimedInput input, long beat) {

    public ClientBeat {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
    }
}
