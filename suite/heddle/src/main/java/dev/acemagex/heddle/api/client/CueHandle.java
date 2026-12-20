package dev.acemagex.heddle.api.client;

import net.minecraft.core.BlockPos;

/**
 * A shown cue. Implemented by Heddle only. A cue belongs to the level it was shown in: every cue is cleared when the
 * player respawns, changes dimension or leaves the world, and its handle then answers {@link #shown()} false. Client
 * thread only.
 *
 * <p>Since 0.7.0.
 */
public interface CueHandle {

    /** Moves the cue to another block and faces, keeping its colour. Does nothing once it is no longer shown. */
    void move(BlockPos pos, CueFaces faces);

    /** Takes the cue away. Calling it again does nothing. */
    void remove();

    /** Whether the cue is still drawn. */
    boolean shown();
}
