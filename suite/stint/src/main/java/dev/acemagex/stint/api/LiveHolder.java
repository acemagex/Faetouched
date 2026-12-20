package dev.acemagex.stint.api;

import dev.acemagex.heddle.api.EndReason;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * What {@link LiveMechanic#holders} is handed (Stint 0.9.0): who joined or left, and for one who left, why their session
 * ended. Read by accessor, never by a record pattern.
 */
public record LiveHolder<M, C, L>(LiveContext<M, C, L> ctx, ServerPlayer player, HolderChange change, Optional<EndReason> why) {

    public LiveHolder {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(change, "change");
        Objects.requireNonNull(why, "why");
    }
}
