package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * What a chunk hold is asked for: the service asking (registered in {@link RegisterHeddleEvent#chunkHolds}), the place
 * that needs it, how many chunks around the place's own are wanted, and the player it counts for.
 *
 * @param margin chunks kept on every side of the place's own: 0 is that chunk alone, 1 is nine chunks. The server's
 *               {@code max_margin} bounds it
 * @param player whose cap it counts under (whoever built or started it); empty when nobody is known, and then only the
 *               server's cap applies
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public record HoldRequest(ResourceLocation service, ServerLevel level, BlockPos at, int margin, Optional<UUID> player) {
    public HoldRequest {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(level, "level");
        at = Objects.requireNonNull(at, "at").immutable();
        if (margin < 0) throw new IllegalArgumentException("a margin is a whole number of chunks from 0, not " + margin);
        Objects.requireNonNull(player, "player");
    }

    /** For a place nobody is known to own. */
    public HoldRequest(final ResourceLocation service, final ServerLevel level, final BlockPos at, final int margin) {
        this(service, level, at, margin, Optional.empty());
    }
}
