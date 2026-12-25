package dev.acemagex.stint.replay;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * Where a piece stands and how it is turned from the way recordings are written. A recording holds every place as if its piece
 * stood at the world's origin unturned, so it can be played at any other. {@code origin}: the piece's block, a tall one's lower. Internal.
 */
public record Frame(BlockPos origin, Rotation turn) {

    public Frame {
        origin = Objects.requireNonNull(origin, "origin").immutable();
        Objects.requireNonNull(turn, "turn");
    }

    /** From the world into a recording. */
    public Vec3 in(final Vec3 world) {
        return Turn.point(world.subtract(Vec3.atLowerCornerOf(origin)), Turn.back(turn));
    }

    /** From a recording into the world here. */
    public Vec3 out(final Vec3 kept) {
        return Turn.point(kept, turn).add(Vec3.atLowerCornerOf(origin));
    }
}
