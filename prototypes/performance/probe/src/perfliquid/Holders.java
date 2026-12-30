package perfliquid;

import net.minecraft.server.level.ChunkHolder;

/** The chunk store's own look-up of a chunk's holder, which the game keeps private. */
public interface Holders {
    ChunkHolder perfliquid$holder(long pos);
}
