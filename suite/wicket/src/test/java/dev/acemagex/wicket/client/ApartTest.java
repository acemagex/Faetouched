package dev.acemagex.wicket.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** The thread that reads a world's data: one and the same for every world, in order, and what fails comes out as it went in. */
class ApartTest {

    @Test
    void everyWorldIsReadOnOneThreadAndInOrder() throws Exception {
        final Set<Thread> on = ConcurrentHashMap.newKeySet();
        for (int world = 0; world < 5; world++) {
            final List<Integer> done = new CopyOnWriteArrayList<>();
            Apart.read(() -> {
                on.add(Thread.currentThread());
                CompletableFuture<Void> all = CompletableFuture.completedFuture(null);
                // as the game chains the steps of its mods: each waits for the one before it
                for (int i = 0; i < 40; i++) {
                    final int step = i;
                    all = all.thenRunAsync(() -> {
                        on.add(Thread.currentThread());
                        done.add(step);
                    }, Apart.steps());
                }
                return all;
            }).get(10, TimeUnit.SECONDS);
            assertEquals(IntStream.range(0, 40).boxed().toList(), done);
        }
        assertEquals(1, on.size(), "a mod that keeps something for every thread keeps it once");
        assertTrue(on.iterator().next().isDaemon(), "it never holds up the end of the game");
    }

    @Test
    void whatFailsIsToldAsTheGameTellsIt() throws Exception {
        final IllegalStateException fault = new IllegalStateException("a pack that can't be read");
        final ExecutionException atOnce = assertThrows(ExecutionException.class, () -> Apart.read(() -> { throw fault; }).get(10, TimeUnit.SECONDS));
        assertSame(fault, atOnce.getCause());
        final ExecutionException inAStep = assertThrows(ExecutionException.class, () -> Apart.read(() -> CompletableFuture.runAsync(() -> { throw fault; }, Apart.steps())).get(10, TimeUnit.SECONDS));
        assertSame(fault, inAStep.getCause());
        // and the next world is read all the same
        assertEquals("read", Apart.read(() -> CompletableFuture.supplyAsync(() -> "read", Apart.steps())).get(10, TimeUnit.SECONDS));
    }
}
