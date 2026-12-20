package dev.acemagex.heddle.api;

/**
 * Watching a held zone (the author's rule, 2026-12-11: a held zone that is disturbed fails its stint; it is noticed, not
 * prevented). The holding mod watches the part of its zone it cares about and is told of every block there that stops
 * being what it expects; it decides what counts. Implemented by Heddle only; reached through
 * {@link HeddleApi#zoneWatches()}. Server thread only.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 7, "A held zone's watch"). Documentation: suite/heddle/docs/actions.md.
 */
public interface ZoneWatches {
    /** The most positions one watch covers (64 x 16 x 64). */
    int MAX_VOLUME = 64 * 16 * 64;

    /**
     * Starts a watch. The expected state is the watched box as it is now (positions whose chunk is not loaded are taken
     * as they are when it loads, with no notice). Refused (thrown) for a box over {@link #MAX_VOLUME} or outside the
     * build height. A watch lives until {@link ZoneWatch#stop()} or the server stops; it is not saved: a holder watches
     * again after a restart.
     */
    ZoneWatch watch(WatchRequest request);

    /** The longest a mod's note lasts, in ticks. */
    int MAX_NOTE_TICKS = 20;

    /**
     * Notes a cause of a mod's own at a position, under its key (a gas mod's {@code effluvia:gas}): a change found there
     * while the note lives is reported as {@link DisturbanceCause#OTHER} with that key. Note it <b>before</b> changing the
     * block, in the same tick: a change with neighbour updates is compared at once, so a note made after it is too late.
     * The note lives through the tick it is made in and {@code ticks} more (1 to {@link #MAX_NOTE_TICKS}); it covers a
     * change made in that tick (compared at once, or at the tick's end), and a later one only if it is seen while the note
     * lives (at once with neighbour updates; a change with none may be found by the slow check after the note has gone).
     * A later note at a position replaces an earlier one, as the game's events' do (a mob's griefing guess too, unless the
     * server setting {@code mob_guess_yields} is on; off by default). Does nothing at a position no watch holds.
     *
     * <p>Since 0.11.0 (api-sketch-0.11.md, section 6.3).
     */
    void noteCause(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos, net.minecraft.resources.ResourceLocation key,
            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity by, int ticks);
}
