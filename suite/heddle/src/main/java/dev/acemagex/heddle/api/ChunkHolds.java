package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * Keeping a place loaded and ticking while something runs in it that cannot be worked out afterwards (a process fed by
 * live gas), within the server's caps; past them the place is frozen. Implemented by Heddle only; reached through
 * {@link HeddleApi#chunkHolds()}. Server thread only (any other is refused).
 *
 * <p>One hold per service and block. The first in line are held: a hold keeps its place in line from its first request
 * until it is released, so a frozen one is held as soon as one before it that filled its cap goes, and a new one never
 * pushes an older one out. Holds are saved. After a restart each must be asked for again once its chunk has loaded (a
 * block entity does it in {@code onLoad}), or it is dropped.
 *
 * <p>Each hold has a clock of its own ({@link HoldView#time}), which stands still while the place does. Count time by it.
 *
 * <p>A place that only needs elapsed time (drying, cooling) needs no hold: work it out when it loads.
 *
 * <p>Since 0.22.0. Provisional until its first user ships. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public interface ChunkHolds {

    /** The widest margin a server can allow. */
    int MOST_MARGIN = 4;

    /**
     * Asks for a hold, or confirms the one already there (after a restart, or at any time: asking again changes only its
     * margin and its player). Answers what it is now: {@link HoldState#HELD}, or {@link HoldState#FROZEN} with the reason,
     * which the caller shows to the player. The chunks themselves are held from the end of the tick on.
     *
     * @throws IllegalArgumentException for a service not registered in {@link RegisterHeddleEvent#chunkHolds}
     */
    HoldView request(HoldRequest request);

    /** Lets a place go: its process ended, or its block is gone. Nothing happens if it had no hold. */
    void release(ResourceLocation service, ServerLevel level, BlockPos at);

    /** The hold a service has at a block, as it is now; also one read from the save that is not confirmed yet. */
    Optional<HoldView> get(ResourceLocation service, ServerLevel level, BlockPos at);

    /** Every hold on the server, in line order, held and frozen, in every dimension. */
    List<HoldView> all();
}
