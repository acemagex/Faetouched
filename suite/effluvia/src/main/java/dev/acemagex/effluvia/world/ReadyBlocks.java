package dev.acemagex.effluvia.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Blocks read without ever waiting for a chunk. Server thread only. */
final class ReadyBlocks {

    private ReadyBlocks() {
    }

    /**
     * The block here, or null outside the build height, where blocks do not tick, and in a chunk still being made. The last
     * needs asking: {@code shouldTickBlocksAt} already says yes for such a chunk, and {@code getBlockState} would then hold
     * the server until it is finished.
     */
    static BlockState at(final ServerLevel level, final BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.shouldTickBlocksAt(pos)) {
            return null;
        }
        final LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }
}
