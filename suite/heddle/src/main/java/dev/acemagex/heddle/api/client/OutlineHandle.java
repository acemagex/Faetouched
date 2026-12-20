package dev.acemagex.heddle.api.client;

import net.minecraft.core.BlockPos;

/**
 * A shown outline. Implemented by Heddle only. Like a cue, it belongs to the level it was shown in: every outline is
 * cleared when the player respawns, changes dimension or leaves the world, and its handle then answers {@link #shown()}
 * false. Client thread only.
 *
 * <p>Since 0.12.0.
 */
public interface OutlineHandle {

    /** Moves the outline to another block, keeping its colour, width and depth. Does nothing once it is no longer shown. */
    void move(BlockPos pos);

    /** Takes the outline away. Calling it again does nothing. */
    void remove();

    /** Whether the outline is still drawn. */
    boolean shown();
}
