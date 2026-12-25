package dev.acemagex.effluvia.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

/** Blocks read and written without ever waiting for a chunk. Server thread only. */
public final class ReadyBlocks {

    private ReadyBlocks() {
    }

    /**
     * The block here, or null outside the build height and where blocks do not tick or the chunk or one beside it is still
     * being made. {@code shouldTickBlocksAt} alone says yes for such a chunk, and a read would then hold the server until it
     * is finished. The chunks beside it count because a write here makes the game read the blocks around it.
     */
    static BlockState at(final ServerLevel level, final BlockPos pos) {
        return level.isOutsideBuildHeight(pos) || !ticks(level, ChunkPos.asLong(pos)) ? null : level.getBlockState(pos);
    }

    public static boolean ticks(final ServerLevel level, final long chunk) {
        return level.getChunkSource().isPositionTicking(chunk);
    }
}
