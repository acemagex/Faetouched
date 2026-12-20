package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.CellSnapshot;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stint's workpiece block, {@code stint:workpiece} (since 0.7.0, docs/api-sketch-0.7.md, section 2): one block whose
 * block entity holds a grid of cells, 16 a block, carved by {@code stint:carve} and solid exactly to its cells. For a
 * mod that turns something into a workpiece (a carving's log). A target file finds workpieces like any block
 * ({@code "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 1}: two side by side are one blob too
 * large, and refused). Implemented by Stint only, so it may gain methods.
 */
public interface Workpieces {

    /** Places a whole workpiece at {@code pos}, replacing what is there; false when {@code pos} is not loaded or the block did not place. Server thread. */
    boolean place(ServerLevel level, BlockPos pos);

    /** Whether a block state is a workpiece. */
    boolean is(BlockState state);

    /** A workpiece's cells as they stand (a copy), or empty when {@code pos} holds none. On the level's own thread. */
    Optional<CellSnapshot> cells(Level level, BlockPos pos);
}
