package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.BlockFace;
import java.util.Set;

/**
 * A shown face-set outline. Implemented by Heddle only. Like a block outline, it belongs to the level it was shown in:
 * it is cleared when the player respawns, changes dimension or leaves the world, and its handle then answers
 * {@link #shown()} false. Client thread only.
 *
 * <p>Since 0.15.0.
 */
public interface FaceOutlineHandle {

    /**
     * Replaces the set of faces, keeping the colour, width, depth and {@code flatJoins} (a vein opening face by face as
     * the player digs). Its edges are worked out again here, once, not each frame. Does nothing once it is no longer
     * shown. At most {@link FaceOutline#MAX_FACES} faces.
     */
    void faces(Set<BlockFace> faces);

    /** The outline as it is drawn now. */
    FaceOutline outline();

    /** Takes the outline away. Calling it again does nothing. */
    void remove();

    /** Whether the outline is still drawn. */
    boolean shown();
}
