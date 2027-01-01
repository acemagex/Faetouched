package dev.acemagex.wicket.doorway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

class InTurnTest {

    private final InTurn turn = new InTurn();
    private final List<String> begun = new ArrayList<>();

    private CompletableFuture<String> ask(final String name, final CompletableFuture<String> work) {
        return turn.then(() -> {
            begun.add(name);
            return work;
        });
    }

    @Test
    void theNextBeginsWhenTheOneBeforeHasEnded() {
        final CompletableFuture<String> a = new CompletableFuture<>(), b = new CompletableFuture<>();
        final CompletableFuture<String> first = ask("a", a), second = ask("b", b);
        assertEquals(List.of("a"), begun);
        a.complete("one");
        assertEquals(List.of("a", "b"), begun);
        assertFalse(second.isDone());
        b.complete("two");
        assertEquals("one", first.join());
        assertEquals("two", second.join());
    }

    @Test
    void oneThatFailsHoldsNobodyUp() {
        final CompletableFuture<String> a = new CompletableFuture<>();
        final CompletableFuture<String> first = ask("a", a);
        final CompletableFuture<String> second = turn.then(() -> {
            throw new IllegalStateException("before it began");
        });
        final CompletableFuture<String> third = ask("c", CompletableFuture.completedFuture("three"));
        a.completeExceptionally(new IllegalStateException("on its way"));
        assertThrows(CompletionException.class, first::join);
        assertThrows(CompletionException.class, second::join);
        assertEquals("three", third.join());
        assertTrue(begun.equals(List.of("a", "c")));
    }
}
