package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.CellSnapshot;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stint's workpiece block, {@code stint:workpiece} (since 0.7.0, docs/api-sketch-0.7.md, section 2): one block whose
 * block entity holds a grid of cells, 16 a block, carved by {@code stint:carve} and solid exactly to its cells. For a
 * mod that turns something into a workpiece (a carving's log). A target file finds workpieces like any block
 * ({@code "kind": "heddle:block_blob", "blocks": "stint:workpiece", "max_size": 1}: there two side by side are one blob too
 * large, and refused). Implemented by Stint only, so it may gain methods.
 */
public interface Workpieces {

    /** Places a whole workpiece at {@code pos}, from no item, replacing what is there; false when {@code pos} is not loaded or the block did not place. Server thread. */
    boolean place(ServerLevel level, BlockPos pos);

    /**
     * A player places a whole workpiece from an item (since 0.14.0): one is taken off {@code from}, unless the player's
     * building is free, and the piece keeps a copy of it, components and all. Refused as a block's own placing would be:
     * where a block or an entity stands, where the player may not build, or by a mod that cancels the game's place event.
     * Nothing changes unless the answer is {@link WorkpieceResult#DONE}, and that answer is final, also inside an item's own
     * use: the place event has been asked by then. Reach is the caller's to check. Server thread.
     *
     * <p>Until the piece is used, breaking it by any means drops the item, and {@link #take} gives it back. It is used once
     * a cell is carved, or a stint on it completes or fails: from then it gives nothing, so an item is never paid twice.
     *
     * @param pos the piece's block, the lower one of a tall piece
     * @param face the side of the neighbouring block it is placed against, as the use of an item on a block gives it
     * @param from the player's own stack, shrunk by one
     * @param tall two blocks high rather than one
     * @param pattern the saved pattern it is to be carved into, for a carve step whose guide is the workpiece's own
     */
    WorkpieceResult placeFrom(ServerPlayer player, BlockPos pos, Direction face, ItemStack from, boolean tall, Optional<ResourceLocation> pattern);

    /**
     * A player takes back an unused workpiece (since 0.14.0): it goes, both blocks of a tall one, and the item it was
     * placed from is given to them, at their feet when it does not fit. Refused as a break by hand would be, and while a
     * stint is under way on it, to a creative player too. {@code pos} is either block. Reach is the caller's to check. Server thread.
     */
    WorkpieceResult take(ServerPlayer player, BlockPos pos);

    /**
     * The item a workpiece was placed from (a copy), used or not, so what is made of it can depend on it; empty for one
     * placed by code, or where there is none. {@code pos} is either block of a tall one. Server only: clients are not sent it.
     * Since 0.14.0.
     */
    Optional<ItemStack> placedFrom(ServerLevel level, BlockPos pos);

    /** Whether a block state is a workpiece. */
    boolean is(BlockState state);

    /** A workpiece's cells as they stand (a copy), or empty when {@code pos} holds none. On the level's own thread. */
    Optional<CellSnapshot> cells(Level level, BlockPos pos);
}
