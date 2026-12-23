package dev.acemagex.heddle.api;

import net.minecraft.server.level.ServerLevel;

/**
 * Told when a hold of the service it was registered with changes on its own: never of the hold a
 * {@link ChunkHolds#request} or {@link ChunkHolds#release} was about (its caller knows), but of every other one it changed. Implemented by mods.
 * Server thread, at the end of a server tick. The place's chunk may be unloaded: read it with {@code getChunkNow}, never
 * load it for this. Every method has an empty default. A listener that throws is logged and the others are still told.
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public interface HoldListener {

    /** Room was found: its chunks load now, if they are not. Its time is {@link HoldView#elapsed}. */
    default void thawed(final ServerLevel level, final HoldView hold) {
    }

    /**
     * It lost its room, because a cap was lowered or a hold before it was given to its player ({@code hold.why()} says
     * which cap). Its chunks may unload from the next tick on, so work its time out now if its chunk is loaded, and tell
     * whoever is there.
     */
    default void frozen(final ServerLevel level, final HoldView hold) {
    }

    /**
     * It is forgotten: after a restart its chunk was loaded and the service never asked for it again, or its chunk is no
     * longer in the world. {@code hold} is as it was.
     */
    default void dropped(final ServerLevel level, final HoldView hold) {
    }
}
