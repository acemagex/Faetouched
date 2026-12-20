package dev.acemagex.stint.api;

import java.util.Objects;

/** An act handed to {@link LiveMechanic#act}. Read by accessor, never by a record pattern. */
public record LiveAct<M, C, A, L>(LiveContext<M, C, L> ctx, A act, ActSource source) {

    public LiveAct {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(act, "act");
        Objects.requireNonNull(source, "source");
    }
}
