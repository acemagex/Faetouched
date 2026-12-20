package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;

/** What a {@link HudPiece} is asked about each frame: the client player. Since 0.7.0. */
public record HudQuery(LocalPlayer player) {

    public HudQuery {
        Objects.requireNonNull(player, "player");
    }
}
