package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * One peg of a pattern board: where the pattern hangs that a station goes by. A station that was picked for from a board keeps this, and
 * asks {@link #still} before the pattern counts, so that nothing is ever made by one that is no longer there.
 *
 * <p>Since 0.38.0 (suite/heddle/docs/patterns.md).
 *
 * @param board where the board is
 * @param peg   which of its pegs, from 0
 */
public record PatternPeg(BlockPos board, int peg) {

    public PatternPeg {
        board = Objects.requireNonNull(board, "board").immutable();
        if (peg < 0) throw new IllegalArgumentException("a board's pegs count from 0, not " + peg);
    }

    /** Whether exactly this pattern still hangs here. It loads no chunk and makes no block entity, so it may be asked at any moment. Server thread. */
    public StillThere still(final Level level, final ItemStack pattern) {
        final LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(board.getX()), SectionPos.blockToSectionCoord(board.getZ()));
        if (chunk == null) return StillThere.UNKNOWN;
        return chunk.getBlockEntity(board, LevelChunk.EntityCreationType.CHECK) instanceof final PatternBoard b && !pattern.isEmpty() && ItemStack.isSameItemSameComponents(b.hangs(peg), pattern)
                ? StillThere.THERE : StillThere.GONE;
    }
}
