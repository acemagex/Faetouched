package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;

/**
 * A hit inside a window, after the server's bound ({@link TimedInputHandler#hit}): the beat, how far from it the press
 * fell in ticks (negative: early), and the block and face struck. Since 0.7.0.
 */
public record TimedHit(ServerPlayer player, TimedInput input, long beat, double offsetTicks, BlockPos pos, Direction face) {

    public TimedHit {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(face, "face");
    }
}
