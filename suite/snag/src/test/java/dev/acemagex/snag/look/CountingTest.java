package dev.acemagex.snag.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CountingTest {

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
        for (final String name : List.of("G1 Young Generation", "G1 Old Generation", "ZGC Minor Pauses", "ZGC Major Pauses", "PS MarkSweep")) assertTrue(Pauses.stopsEverything(name), name);
        for (final String name : List.of("G1 Concurrent GC", "ZGC Minor Cycles", "ZGC Major Cycles")) assertFalse(Pauses.stopsEverything(name), name);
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
