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
 * @param since  the game time its state began, for show: count time by {@link #elapsed}
 * @param limit  the cap a frozen hold waits for, {@link HoldLimit#NONE} for a held one
 * @param time   the place's own clock: it runs with the game time, and stands still while the place does, that is while it
 *               is frozen and the game does not tick its chunk
 * @param begun  what that clock said when this hold was made
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public record HoldView(ResourceLocation service, ResourceKey<Level> dimension, BlockPos at, int margin, Optional<UUID> player, HoldState state, long since,
        HoldLimit limit, long time, long begun) {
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
     * How many ticks to count for the place since it last worked its time out; keep {@link #time} for the next time.
     * Nothing from before this hold was made is counted, so a place that let its hold go, or lost it, gets no time for
     * the gap.
     *
     * @param workedOut the {@link #time} of its hold when it last did
     */
    public long elapsed(final long workedOut) {
        return Math.max(0L, time - Math.max(workedOut, begun));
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
