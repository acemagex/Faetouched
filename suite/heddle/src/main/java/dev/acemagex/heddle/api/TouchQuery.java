package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One question to the touch point: who acts, where, how, who asks (the asking mod's cause: a knack's behaviour, a
 * stint's harvest), and from where. A record, so a later field reaches every {@link TouchGuard} without a change to its
 * signature. Since 0.9.0 it also carries {@code placing}: for a {@link TouchKind#PLACE} question, what would be there (the
 * block a player places, the block a fluid makes); empty otherwise, and empty for a placement by anything but a player, whose game event names the
 * block before it.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
public record TouchQuery(TouchActor actor, ServerLevel level, BlockPos pos, TouchKind kind, ResourceLocation asker, TouchOrigin origin,
        Optional<BlockState> placing) {

    public TouchQuery {
        Objects.requireNonNull(actor, "actor");
        Objects.requireNonNull(level, "level");
        pos = Objects.requireNonNull(pos, "pos").immutable();
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(asker, "asker");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(placing, "placing");
    }

    /** A question with nothing being placed (as in 0.7.0 and 0.8.0). */
    public TouchQuery(final TouchActor actor, final ServerLevel level, final BlockPos pos, final TouchKind kind, final ResourceLocation asker, final TouchOrigin origin) {
        this(actor, level, pos, kind, asker, origin, Optional.empty());
    }

    /** The actor when it is a player. */
    public Optional<ServerPlayer> player() {
        return actor instanceof TouchActor.Player p ? Optional.of(p.player()) : Optional.empty();
    }
}
