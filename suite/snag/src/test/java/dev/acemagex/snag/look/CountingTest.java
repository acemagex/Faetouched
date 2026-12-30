package dev.acemagex.snag.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class CountingTest {

    /** Snag's own way of looking may never be the thing it warns of. Java itself makes a stop of its own now and then. */
    @Test
    void lookingAtOneThreadStopsNobodyElse() {
        final Stops stops = Stops.open();
        assumeTrue(stops.known(), "this Java keeps no count of its stops");
        final long me = Thread.currentThread().threadId();
        final long before = stops.count();
        for (int i = 0; i < 300; i++) Watcher.look(Watcher.all()[0], 0);
        final long looking = stops.count() - before;
        for (int i = 0; i < 300; i++) Beat.THREADS.getThreadInfo(new long[] {me}, 10);
        final long asking = stops.count() - before - looking;
        assertTrue(looking < 30, looking + " stops in 300 looks");
        assertTrue(asking >= 299, asking + " stops for 300 questions of a profiler"); // Java counts a stop only after it has let the threads go, so the last may be missing
    }

    @Test
    void whoAsksForStopsIsKnownByItsThread() throws InterruptedException {
        assertNull(Stops.asker());
        final CountDownLatch over = new CountDownLatch(1);
        final Thread sampler = aside("spark-java-sampler-0-1", over::await);
        assertEquals("spark", Stops.asker());
        over.countDown();
        sampler.join();
        assertNull(Stops.asker());
    }

    private interface Work {
        void run() throws InterruptedException;
    }

    private static Thread aside(final String name, final Work work) {
        final Thread thread = new Thread(() -> {
            try {
                work.run();
            } catch (final InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    /** It waits until the thread stands at the lock, however long that takes. */
    @Test
    @Timeout(value = 5, unit = TimeUnit.MINUTES, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aLookShowsWhoHoldsTheLock() throws InterruptedException {
        final Object door = new Object();
        final Thread waits;
        final Look look;
        synchronized (door) {
            waits = aside("waits at the door", () -> {
                synchronized (door) {
                    door.notifyAll();
                }
            });
            while (waits.getState() != Thread.State.BLOCKED) Thread.onSpinWait();
            look = Watcher.look(waits, 7);
        }
        waits.join();
        assertEquals(7, look.at());
        assertEquals(Thread.State.BLOCKED, look.state());
        assertEquals(Thread.currentThread().getName(), look.holder().thread());
        assertTrue(look.stack().length > 0 && look.holder().stack().length > 0);
    }

    private static final long MS = 1_000_000L;

    @Test
    void onlyTheLastTwoSecondsCount() {
        final Lately lately = new Lately();
        for (int i = 0; i < 30; i++) lately.add(100 * MS * i); // three seconds, ten each
        assertEquals(20, lately.count(2_900 * MS));
        assertEquals(0, lately.count(9_000 * MS));
        lately.add(9_100 * MS);
        assertEquals(1, lately.count(9_100 * MS));
    }

    @Test
    void aNegativeClockCountsToo() {
        // System.nanoTime may start anywhere, below zero as well
        final Lately lately = new Lately();
        lately.add(-700 * MS);
        lately.add(-100 * MS);
        assertEquals(2, lately.count(200 * MS));
    }

    @Test
    void spansThatOverlapCountOnce() {
        final List<Span> spans = List.of(new Span(0, 50, "a"), new Span(30, 80, "b"), new Span(200, 300, "c"));
        assertEquals(70, Span.within(spans, 10, 150));
        assertEquals(0, Span.within(spans, 100, 150));
        assertTrue(spans.getLast().touches(250, 400));
        assertFalse(spans.getLast().touches(300, 400));
    }

    @Test
    void whichCollectorsStopEverything() {
        for (final String name : List.of("G1 Young Generation", "G1 Old Generation", "G1 Concurrent GC", "ZGC Minor Pauses", "ZGC Major Pauses", "PS MarkSweep")) assertTrue(Pauses.stopsEverything(name), name);
        for (final String name : List.of("ZGC Minor Cycles", "ZGC Major Cycles", "Shenandoah Cycles")) assertFalse(Pauses.stopsEverything(name), name);
    }

    /** Java's reports count from a moment it doesn't tell. The report that came soonest after its pause shows it. */
    @Test
    void thePausesClockIsFoundFromTheReports() {
        final Pauses pauses = new Pauses();
        final long began = -5_000 * MS; // on nanoTime's clock
        pauses.heard(began + 1_100 * MS, 1_000, 1_020, "a"); // came 80 ms late
        assertEquals(began + 1_080 * MS, pauses.during(began, began + 9_000 * MS).getFirst().from());
        pauses.heard(began + 2_051 * MS, 2_000, 2_050, "b"); // came 1 ms late, so both are known to 1 ms now
        assertEquals(List.of(began + 1_001 * MS, began + 2_001 * MS), pauses.during(began, began + 9_000 * MS).stream().map(Span::from).toList());
        assertEquals(1, pauses.during(began + 2_010 * MS, began + 2_020 * MS).size());
        assertEquals(0, pauses.during(began + 1_100 * MS, began + 1_900 * MS).size());
    }

    @Test
    void aLongHitchIsStillLookedAt() {
        for (final Beat.Kind kind : Beat.Kind.values()) {
            long time = 0;
            int looks = 0;
            while (time < 60_000 * MS) time += Watcher.step(kind, looks++);
            assertTrue(looks > 400 && looks < 500, looks + " looks in a minute");
        }
    }

    @Test
    void threadsOfOneKind() {
        assertEquals("Worker-Main", Sampler.kind("Worker-Main-12"));
        assertEquals("Flywheel Task Executor", Sampler.kind("Flywheel Task Executor #3"));
        assertEquals("c2me-worker", Sampler.kind("c2me-worker-7"));
        assertEquals("Render thread", Sampler.kind("Render thread"));
        assertEquals("pool-thread", Sampler.kind("pool-3-thread-1"));
        assertEquals("C2 CompilerThread", Sampler.kind("C2 CompilerThread0"));
    }
}
