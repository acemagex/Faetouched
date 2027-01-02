package net.faetouched.fixes.fix.worldpreview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The test's own thread is the game's: what is handed to it waits in {@link #game} until {@link #picture} is called. */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class PreparationTest {

    private final Queue<Runnable> game = new ArrayDeque<>();
    private final List<String> done = Collections.synchronizedList(new ArrayList<>());
    private final CountDownLatch mayEnd = new CountDownLatch(1);

    @AfterEach
    void nothingIsLeft() {
        mayEnd.countDown();
        Preparation.putAwayTheLast();
        assertFalse(Preparation.runs());
    }

    private synchronized void toTheGame(Runnable task) {
        game.add(task);
    }

    private synchronized void picture() {
        for (Runnable task = game.poll(); task != null; task = game.poll()) task.run();
    }

    /** The maker hands the drawing over a moment after the map is made. */
    private void picturesUntil(CompletableFuture<?> drawn) {
        while (!drawn.isDone()) {
            picture();
            Thread.onSpinWait();
        }
        drawn.join();
    }

    private CompletableFuture<Void> begin(Preparation map, Runnable making) {
        return map.make(making, run -> CompletableFuture.runAsync(run, task -> new Thread(task).start()));
    }

    private void slowly() {
        try {
            assertTrue(mayEnd.await(10, TimeUnit.SECONDS));
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        done.add("made");
    }

    private void isMade() {
        mayEnd.countDown();
        Preparation.waitForTheLast();
    }

    @Test
    void theMapIsDrawnOnceItIsMadeAndByTheGame() {
        final Preparation map = new Preparation();
        begin(map, this::slowly);
        final CompletableFuture<Void> drawn = map.thenDraw(() -> done.add("drawn"), this::toTheGame);
        picture();
        assertTrue(map.isAwaited());
        assertTrue(Preparation.runs());
        assertEquals(List.of(), done, "pictures go on meanwhile");
        isMade();
        assertFalse(Preparation.runs());
        assertFalse(drawn.isDone(), "only the game draws");
        picturesUntil(drawn);
        assertEquals(List.of("made", "drawn"), done);
        assertTrue(map.isDrawn());
        assertFalse(map.isAwaited());
    }

    /** The page's method asks for both again in its second run. */
    @Test
    void theSecondRunMakesNothing() {
        final Preparation map = new Preparation();
        final Object colours = map.once(Object::new);
        mayEnd.countDown();
        final CompletableFuture<Void> first = begin(map, this::slowly);
        first.join();
        assertSame(first, begin(map, this::slowly));
        assertSame(colours, map.once(Object::new));
        assertEquals(List.of("made"), done);
    }

    /** World Preview has done all at once: there is no thread to do it, or the map was given up before. */
    @Test
    void nothingIsDrawnTwiceIfNothingWasBegun() {
        final CompletableFuture<Void> drawn = new Preparation().thenDraw(() -> done.add("drawn"), this::toTheGame);
        picture();
        assertTrue(drawn.isDone());
        assertEquals(List.of(), done);
    }

    @Test
    void whoPutsItAwayWaitsUntilItIsMade() throws InterruptedException {
        final Preparation map = new Preparation();
        begin(map, this::slowly);
        final CompletableFuture<Void> drawn = map.thenDraw(() -> done.add("drawn"), this::toTheGame);
        new Thread(() -> {
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            mayEnd.countDown();
        }).start();
        Preparation.putAwayTheLast();
        done.add("put away");
        picturesUntil(drawn);
        assertEquals(List.of("made", "put away"), done, "and its map isn't drawn");
    }

    @Test
    void putAwayBetweenTheMakingAndTheDrawing() {
        final Preparation map = new Preparation();
        begin(map, this::slowly);
        final CompletableFuture<Void> drawn = map.thenDraw(() -> done.add("drawn"), this::toTheGame);
        isMade();
        Preparation.putAwayTheLast();
        picturesUntil(drawn);
        assertEquals(List.of("made"), done);
    }

    /** The worker puts away what it had before it makes the next one, on the maker's own thread. */
    @Test
    void theMakerDoesNotWaitForItself() {
        final Preparation map = new Preparation();
        begin(map, () -> {
            Preparation.putAwayTheLast();
            done.add("made");
        }).join();
        map.thenDraw(() -> done.add("drawn"), Runnable::run).join();
        assertEquals(List.of("made", "drawn"), done);
    }

    /** A map that is drawn is none of this class's any more: nobody waits for it, and the next one isn't touched by it. */
    @Test
    void theNextMapIsItsOwn() {
        final Preparation first = new Preparation();
        mayEnd.countDown();
        begin(first, this::slowly).join();
        final CompletableFuture<Void> late = first.thenDraw(() -> done.add("first"), this::toTheGame);
        Preparation.putAwayTheLast();
        final Preparation second = new Preparation();
        begin(second, this::slowly).join();
        picturesUntil(second.thenDraw(() -> done.add("second"), this::toTheGame));
        picturesUntil(late);
        assertEquals(List.of("made", "made", "second"), done);
    }

    @Test
    void aFailureReachesThePageAsBefore() {
        final Preparation map = new Preparation();
        final IllegalStateException broken = new IllegalStateException("broken");
        begin(map, () -> {
            throw broken;
        });
        final CompletableFuture<Void> drawn = map.thenDraw(() -> done.add("drawn"), Runnable::run);
        assertSame(broken, assertThrows(CompletionException.class, drawn::join).getCause());
        assertFalse(Preparation.runs());
        assertEquals(List.of(), done);
    }

    @Test
    void aFailureOfOnePutAwayDoesNot() {
        final Preparation map = new Preparation();
        begin(map, () -> {
            throw new IllegalStateException("broken");
        });
        Preparation.putAwayTheLast();
        map.thenDraw(() -> done.add("drawn"), Runnable::run).join();
        assertEquals(List.of(), done);
    }

    @Test
    void aThreadThatCannotBeHadIsAFailureToo() {
        final Preparation map = new Preparation();
        map.make(() -> done.add("made"), run -> {
            throw new IllegalStateException("no thread");
        });
        assertFalse(Preparation.runs());
        assertThrows(CompletionException.class, () -> map.thenDraw(() -> done.add("drawn"), Runnable::run).join());
        assertEquals(List.of(), done);
    }
}
