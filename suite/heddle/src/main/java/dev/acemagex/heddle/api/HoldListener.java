package dev.acemagex.heddle.api;

import net.minecraft.server.level.ServerLevel;

/**
 * Told when a hold of the service it was registered with changes on its own: never of the hold a
 * {@link ChunkHolds#request} or {@link ChunkHolds#release} was about (its caller knows), but of every other one it changed. Implemented by mods.
 * Server thread, at the end of a server tick. The place's chunk may be unloaded: read it with {@code getChunkNow}, never
 * load it for this. No time is lost by doing nothing here: the hold's own clock keeps it ({@link HoldView#elapsed}). Every method has an empty default. A listener that throws is logged and the others are still told.
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public interface HoldListener {

    /** Room was found: its chunks load from now on, if they are not. */
    default void thawed(final ServerLevel level, final HoldView hold) {
    }

    /**
     * It lost its room to one before it in line, because the caps were changed or that one was given to another player
     * ({@code hold.why()} says which cap it waits for now), and stops once nobody is near. Tell whoever is there.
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
