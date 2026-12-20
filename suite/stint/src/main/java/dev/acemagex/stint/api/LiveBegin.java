package dev.acemagex.stint.api;

import java.util.Objects;
import java.util.Optional;

/** What {@link LiveMechanic#begun} is handed (Stint 0.9.0). Read by accessor, never by a record pattern. */
public record LiveBegin<M, C, L>(LiveContext<M, C, L> ctx, Optional<Object> args) {

    public LiveBegin {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(args, "args");
    }

    /** The begin arguments, when they are of this type. */
    public <T> Optional<T> args(final Class<T> type) {
        return args.filter(type::isInstance).map(type::cast);
    }
}
