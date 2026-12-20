package dev.acemagex.stint.api;

import java.util.Objects;

/** An act handed to {@link StepType#act}. Read by accessor, never by a record pattern. */
public record StepAct<S, T, A>(StepContext<S, T> ctx, A act, ActSource source) {

    public StepAct {
        Objects.requireNonNull(ctx, "ctx");
        Objects.requireNonNull(act, "act");
        Objects.requireNonNull(source, "source");
    }
}
