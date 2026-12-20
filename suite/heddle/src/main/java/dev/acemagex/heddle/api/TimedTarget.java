package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** A block a timed input may apply to, handed to {@link TimedInputHandler#applies}. Since 0.7.0. */
public record TimedTarget(ServerPlayer player, TimedInput input, BlockPos pos, BlockState state, Direction face) {

    public TimedTarget {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(face, "face");
    }
}
