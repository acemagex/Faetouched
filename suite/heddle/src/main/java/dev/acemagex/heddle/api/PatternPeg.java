package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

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

    /** Whether exactly this pattern still hangs here. Server thread. */
    public StillThere still(final Level level, final ItemStack pattern) {
        if (!level.isLoaded(board)) return StillThere.UNKNOWN;
        return level.getBlockEntity(board) instanceof final PatternBoard b && !pattern.isEmpty() && ItemStack.isSameItemSameComponents(b.hangs(peg), pattern)
                ? StillThere.THERE : StillThere.GONE;
    }
}
