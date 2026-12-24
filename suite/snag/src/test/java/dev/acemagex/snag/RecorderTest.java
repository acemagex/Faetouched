package dev.acemagex.snag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import dev.acemagex.snag.judge.Costs;
import dev.acemagex.snag.judge.Diary;
import dev.acemagex.snag.judge.Hitch;
import dev.acemagex.snag.judge.Names;
import dev.acemagex.snag.judge.Page;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.judge.Words;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Span;
import dev.acemagex.snag.look.Stops;
import java.lang.management.ManagementFactory;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** The whole recorder on real threads, without the game: hitches made on purpose, each of a known cause. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class RecorderTest {

    /** Everything outside Java's own modules is "the mod" here: the tests' classes are in no module. */
    private static final Names NAMES = new Names() {
        @Override
        public String modOf(final String module) {
            return module == null ? "testmod" : null;
        }

        @Override
        public boolean isMod(final String id) {
            return id.equals("testmod");
        }

        @Override
        public String nameOf(final String mod) {
            return "Test Mod";
        }

        @Override
        public String broughtBy(final String mod) {
            return null;
        }
    };

    private final AtomicReference<Throwable> trouble = new AtomicReference<>();
    private final List<Hitch> hitches = new CopyOnWriteArrayList<>();
    private Recorder recorder;
    private int slow;

    @BeforeEach
    void start() {
        recorder = new Recorder(NAMES, () -> Around.NOTHING, () -> { }, (clock, hitch, verdict) -> hitches.add(hitch), trouble::set);
        recorder.start();
    }

    @AfterEach
    void stop() {
        recorder.stop();
        assertNull(trouble.get());
    }

    /** Frames of about 5 ms. Counts those that this computer itself made late. */
    private void smooth(final int frames) {
        long last = System.nanoTime();
        for (int i = 0; i < frames; i++) {
            recorder.picture().next();
            LockSupport.parkNanos(5_000_000L);
            final long now = System.nanoTime();
            if (now - last > 45_000_000L) slow++;
            last = now;
        }
    }

    /** On a busy build server these tests would judge the server, not Snag. */
    private void quiet() {
        assumeTrue(slow < 3, "this computer made " + slow + " frames late by itself");
    }

    private Diary.Entry only(final Runnable hitch) throws InterruptedException {
        final List<Diary.Entry> entries = around(hitch);
        assertTrue(!entries.isEmpty() && entries.size() <= 1 + slow, entries + ", late by themselves: " + slow);
        return longest(entries);
    }

    private static Diary.Entry longest(final List<Diary.Entry> entries) {
        return entries.stream().max((a, b) -> Long.compare(a.longest(), b.longest())).orElseThrow();
    }

    private List<Diary.Entry> around(final Runnable hitch) throws InterruptedException {
        smooth(100);
        recorder.picture().next();
        hitch.run();
        smooth(20);
        Thread.sleep(1_600); // the clerk waits a second for Java's reports
        quiet();
        return recorder.diary().entries();
    }

    private static void work(final long ms) {
        final long until = System.nanoTime() + ms * 1_000_000L;
        double x = 1;
        while (System.nanoTime() < until) x = Math.sin(x) + 1;
        if (x == 42) throw new IllegalStateException();
    }

    @Test
    void nothingToFindInASmoothRun() throws InterruptedException {
        smooth(100);
        smooth(400);
        Thread.sleep(1_200);
        quiet();
        final List<Diary.Entry> entries = recorder.diary().entries();
        assertTrue(entries.stream().mapToInt(Diary.Entry::times).sum() <= slow, entries + ", late by themselves: " + slow);
    }

    @Test
    void workOnTheThreadItself() throws InterruptedException {
        final Diary.Entry entry = only(() -> work(250));
        assertEquals("testmod", entry.verdict().mod());
        assertEquals(Why.WORKING, entry.verdict().why());
        assertTrue(entry.longest() >= 250_000_000L);
    }

    @Test
    void aLockThatAHelperHolds() throws InterruptedException {
        final Object door = new Object();
        final CountDownLatch shut = new CountDownLatch(1);
        final Thread helper = new Thread(() -> {
            synchronized (door) {
                shut.countDown();
                work(250);
            }
        }, "Test helper #3");
        final Diary.Entry entry = only(() -> {
            helper.start();
            try {
                shut.await();
            } catch (final InterruptedException e) {
                throw new IllegalStateException(e);
            }
            synchronized (door) {
                work(1);
            }
        });
        assertEquals(Why.LOCK, entry.verdict().why());
        assertEquals("Test helper #3", entry.verdict().holder());
        assertTrue(entry.example().holder().stack().length > 0, "what the holder was doing");
    }

    @Test
    void aWaitForAnotherThread() throws InterruptedException {
        final Diary.Entry entry = only(() -> LockSupport.parkNanos(250_000_000L));
        assertEquals(Why.WAITING, entry.verdict().why());
    }

    @Test
    void javaClearingItsMemory() throws InterruptedException {
        // Many small things that point at each other: a thorough clearing has to walk through them all.
        final Object[][] full = new Object[3_000][];
        for (int i = 0; i < full.length; i++) {
            full[i] = new Object[2_000];
            for (int k = 0; k < full[i].length; k++) full[i][k] = new long[] {i, k};
        }
        final long before = spent();
        final List<Diary.Entry> entries = around(System::gc);
        final long took = spent() - before;
        assertTrue(full[7][7] != null);
        assumeTrue(took > 100, "this Java cleared its memory in " + took + " ms, too fast for a hitch");
        assertEquals(Why.MEMORY, longest(entries).verdict().why());
    }

    private static long spent() {
        return ManagementFactory.getGarbageCollectorMXBeans().stream().filter(b -> !b.getName().contains("Cycles")).mapToLong(b -> Math.max(0, b.getCollectionTime())).sum();
    }

    @Test
    void restingItFindsNothing() throws InterruptedException {
        recorder.rest(true);
        smooth(50);
        recorder.picture().next();
        work(200);
        recorder.picture().next();
        Thread.sleep(1_200);
        assertEquals(List.of(), recorder.diary().entries());
    }

    /** The game's threads hand things over here, so nothing in it may be a lock. */
    @Test
    void thePileTakesNoMoreThanItHolds() {
        final Pile<String> pile = new Pile<>(2);
        assertTrue(pile.add("a") && pile.add("b"));
        assertFalse(pile.add("c"));
        assertEquals("a", pile.next());
        assertTrue(pile.add("d"));
        assertEquals(List.of("b", "d"), List.of(pile.next(), pile.next()));
        assertNull(pile.next());
    }

    /**
     * Three threads that ask Java for all stacks without a break, as a profiler does more seldom. One other is slow to halt, as
     * a thread without a processor is on a full computer, and all wait for it.
     */
    @Test
    void stopsThatAProfilerAsksFor() throws InterruptedException {
        assumeTrue(Stops.open().known(), "this Java keeps no count of its stops");
        final AtomicBoolean ask = new AtomicBoolean();
        final AtomicBoolean over = new AtomicBoolean();
        final byte[] from = new byte[64 << 20];
        final byte[] to = new byte[64 << 20];
        aside("slow to halt", () -> {
            while (!over.get()) {
                if (ask.get()) System.arraycopy(from, 0, to, 0, from.length);
                else LockSupport.parkNanos(1_000_000L);
            }
        });
        for (int i = 0; i < 3; i++) aside("spark-java-sampler-0-" + i, () -> {
            while (!over.get()) {
                if (ask.get()) ManagementFactory.getThreadMXBean().dumpAllThreads(false, false);
                else LockSupport.parkNanos(1_000_000L);
            }
        });
        try {
            final Diary.Entry entry = only(() -> {
                ask.set(true);
                work(300);
                ask.set(false);
            });
            assertTrue(entry.stopped() > 0 && entry.stops() > 1, entry.toString());
            final Hitch longest = hitches.stream().max(Comparator.comparingLong(h -> h.late().length())).orElseThrow();
            final long noted = Span.within(longest.standstills(), longest.late().start(), longest.late().end());
            assertTrue(2 * noted > entry.stopped() || entry.stopped() < 20_000_000L, noted + " of " + entry.stopped() + " ns noted by the watcher");
            assumeTrue(2 * entry.stopped() >= entry.longest(), "too few stops to judge: " + entry);
            assertEquals(Why.STANDSTILL, entry.verdict().why(), entry.toString());
            assertEquals("spark", entry.verdict().mod());
        } finally {
            over.set(true);
        }
    }

    private static void aside(final String name, final Runnable work) {
        final Thread thread = new Thread(work, name);
        thread.setDaemon(true);
        thread.start();
    }

    @Test
    void whatEachModCosts() throws InterruptedException {
        final AtomicReference<Costs.Table> table = new AtomicReference<>();
        smooth(20);
        assertTrue(recorder.costs(2, "here", table::set));
        assertFalse(recorder.costs(2, null, other -> trouble.set(new IllegalStateException("two at once"))), "one at a time");
        final long until = System.nanoTime() + 4_000_000_000L; // the clerk counts once a second
        while (System.nanoTime() < until) {
            recorder.picture().next();
            work(8);
            LockSupport.parkNanos(2_000_000L);
        }
        assertTrue(table.get() != null, "the table came");
        assertTrue(table.get().looks() > 60, table.get().toString());
        assertEquals("testmod", table.get().rows().getFirst().mod());
        final double frame = table.get().frame();
        assertTrue(frame > 7 && frame < 40, "a frame of 10 ms was put at " + frame);
        final String page = new Page(new Words(NAMES, ZoneOffset.UTC)).write(recorder.diary(), List.of(table.get()), System.currentTimeMillis());
        assertTrue(page.contains("What each mod costs") && page.contains("<td>Test Mod</td>"), page);
    }

    /** Whatever goes wrong inside Snag, the game goes on, and whoever asks is told. */
    @Test
    void whenItBreaksItSaysSo() throws InterruptedException {
        final AtomicReference<Throwable> seen = new AtomicReference<>();
        final Recorder broken = new Recorder(NAMES, () -> {
            throw new IllegalStateException("asked at a bad moment");
        }, () -> { }, (clock, hitch, verdict) -> {
            throw new OutOfMemoryError("made up");
        }, seen::set);
        broken.start();
        broken.picture().next();
        work(150);
        broken.picture().next(); // asks what went on around it, which fails, on the game's own thread
        Thread.sleep(2_500);
        assertTrue(seen.get() instanceof OutOfMemoryError, String.valueOf(seen.get()));
        assertTrue(broken.broken().contains("made up"));
        final String page = new Page(new Words(NAMES, ZoneOffset.UTC)).write(broken.diary(), List.of(), System.currentTimeMillis());
        assertTrue(page.contains("Snag broke and stopped looking"), page);
        broken.picture().next();
        work(100);
        broken.picture().next();
    }

    @Test
    void aBeatOnAnotherThreadStartsAfresh() throws InterruptedException {
        // the world's thread is a new one after each world that is opened; the time between is nobody's hitch
        recorder.world().next();
        final Thread other = new Thread(() -> recorder.world().next());
        Thread.sleep(200);
        other.start();
        other.join();
        Thread.sleep(1_200);
        assertEquals(0, recorder.diary().hitches(Beat.Kind.WORLD));
    }
}
