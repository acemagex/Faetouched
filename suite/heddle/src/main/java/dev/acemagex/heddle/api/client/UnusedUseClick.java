package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.HitResult;

/** An unused right-click on the client, handed to an {@link UnusedUseClientHandler}. Since 0.7.0. */
public record UnusedUseClick(LocalPlayer player, HitResult hit, boolean whileMining) {

    public UnusedUseClick {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(hit, "hit");
    }
}
