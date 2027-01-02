package dev.acemagex.heddle.api;

import net.minecraft.world.item.ItemStack;

/**
 * A board on which patterns hang, for the stations near it to go by. Implemented by the board's block entity. Server thread.
 *
 * <p>Since 0.38.0 (suite/heddle/docs/patterns.md).
 */
public interface PatternBoard {

    /** What hangs at this peg now; empty for nothing, or where there is no such peg. Read only. */
    ItemStack hangs(int peg);
}
