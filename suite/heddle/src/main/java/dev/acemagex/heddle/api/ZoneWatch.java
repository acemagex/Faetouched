package dev.acemagex.heddle.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A running watch ({@link ZoneWatches#watch}). Implemented by Heddle only. Server thread only.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 7, "A held zone's watch"). Documentation: suite/heddle/docs/actions.md.
 */
public interface ZoneWatch {
    BoundingBox watched();

    /** Whether it still runs. */
    boolean live();

    /**
     * What the holder expects at a position from now on (its own board changing: tilling, a rock breaking down, a plant
     * growing). Call it before changing the block: a change to what is expected is never a disturbance. Refused (thrown)
     * outside the watched box.
     */
    void setExpected(BlockPos pos, BlockState state);

    /** {@link #setExpected} and then the block placed (with the game's usual updates): the holder's own change, in one call. */
    void place(BlockPos pos, BlockState state);

    /** Compares every loaded watched position now (when the holder acts), telling the listener of each difference. */
    void check();

    /** Ends the watch; nothing more is told. */
    void stop();
}
