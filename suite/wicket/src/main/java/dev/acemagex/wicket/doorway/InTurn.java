package dev.acemagex.wicket.doorway;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** Work that must not overlap: each piece begins when the one before it has ended, well or not. Asked from one thread. */
public final class InTurn {

    private CompletableFuture<?> last = CompletableFuture.completedFuture(null);

    public <T> CompletableFuture<T> then(final Supplier<CompletableFuture<T>> work) {
        final CompletableFuture<T> now = last.thenCompose(x -> work.get());
        // without its result, which nobody may want any more
        last = now.handle((x, e) -> null);
        return now;
    }
}
