package dev.acemagex.stint.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/** What {@link LiveMechanic#ended} is handed (Stint 0.9.0): why, and the failure's detail when there is one. Read by accessor, never by a record pattern. */
public record LiveEnd<M, C, L>(LiveContext<M, C, L> ctx, StintEndReason reason, Optional<Component> detail) {

    public LiveEnd {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(detail, "detail");
    }
}
