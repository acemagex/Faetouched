package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * A chunk hold as it stood when it was asked about. A plain value: ask {@link ChunkHolds#get} again for a later one.
 *
 * @param margin the chunks around the place's own that are wanted, within the server's {@code max_margin}
 * @param since  the level's game time from which the state holds; {@link #elapsed} is what to count by it
 * @param limit  the cap a frozen hold waits for, {@link HoldLimit#NONE} for a held one
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public record HoldView(ResourceLocation service, ResourceKey<Level> dimension, BlockPos at, int margin, Optional<UUID> player, HoldState state, long since,
        HoldLimit limit) {
    public HoldView {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(limit, "limit");
    }

    public boolean held() {
        return state == HoldState.HELD;
    }

    /**
     * How much game time to count for the place: all of it while it is held, and while it is frozen only what passed
     * since its chunk was loaded (somebody near keeps a frozen place going). Use this and not {@code now - from}: a
     * place whose turn comes while it is unloaded finds itself held when it loads, and the plain difference would count
     * the time it was frozen too.
     *
     * @param from   when the place last worked out its time
     * @param loaded when its chunk was loaded this time (a block entity notes it in {@code onLoad})
     * @param now    the level's game time, as both of the others
     */
    public long elapsed(final long from, final long loaded, final long now) {
        return Math.max(0L, now - Math.max(from, state == HoldState.FROZEN ? loaded : Math.min(since, loaded)));
    }

    /** Why it is frozen, in words for a player; empty when it is held. */
    public Optional<Component> why() {
        return switch (limit) {
            case NONE -> Optional.empty();
            case PLAYER -> Optional.of(Component.translatable("heddle.hold.frozen.player"));
            case SERVER -> Optional.of(Component.translatable("heddle.hold.frozen.server"));
        };
    }
}
