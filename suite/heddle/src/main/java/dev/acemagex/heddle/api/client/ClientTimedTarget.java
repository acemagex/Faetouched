package dev.acemagex.heddle.api.client;

import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** A block the client asks a {@link TimedInputClientHandler} about ({@code applies}). Since 0.7.0. */
public record ClientTimedTarget(LocalPlayer player, ClientTimedInput input, BlockPos pos, BlockState state) {

    public ClientTimedTarget {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(state, "state");
    }
}
