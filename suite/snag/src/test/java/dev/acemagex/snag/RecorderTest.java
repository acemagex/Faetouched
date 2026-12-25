package dev.acemagex.snag;

import static dev.acemagex.snag.Computer.AT_A_LOCK;
import static dev.acemagex.snag.Computer.MS;
import static dev.acemagex.snag.Computer.WAITS;
import static dev.acemagex.snag.Computer.WORKS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.snag.Computer.Doing;
import dev.acemagex.snag.judge.Costs;
import dev.acemagex.snag.judge.Diary;
import dev.acemagex.snag.judge.Hitch;
import dev.acemagex.snag.judge.Names;
import dev.acemagex.snag.judge.Page;
import dev.acemagex.snag.judge.Split;
import dev.acemagex.snag.judge.Verdict;
import dev.acemagex.snag.judge.Verdict.Why;
import dev.acemagex.snag.judge.Words;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Beat;
import dev.acemagex.snag.look.Pace;
import dev.acemagex.snag.look.Span;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The whole recorder without the game: hitches made on purpose, each of a known cause. The computer is made up ({@link Computer}) and
 * the test gives the watcher and the clerk their turns, so nothing here depends on how fast or how busy the real one is.
 */
class RecorderTest {

    /** Everything outside Java's own modules is "the mod" here: the tests' classes are in no module. */
    static final Names NAMES = new Names() {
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

    private record Late(Hitch hitch, Split split) {
    }

    private final Computer computer = new Computer();
    private final AtomicReference<Throwable> trouble = new AtomicReference<>();
    private final List<Hitch> hitches = new ArrayList<>();
    private final List<Late> late = new ArrayList<>();
    private final List<Pace.Second> seconds = new ArrayList<>();
    private Recorder recorder;
    /** When the two want to wake. */
    private long watcher;
    private long clerk;

    @BeforeEach
    void start() {
        start(() -> Around.NOTHING, new Recorder.Listener() {
            @Override
            public void hitch(final long clock, final Hitch hitch, final Verdict verdict) {
                hitches.add(hitch);
            }

            @Override
            public void late(final long clock, final Hitch hitch, final Split split) {
                late.add(new Late(hitch, split));
            }

            @Override
            public void second(final long clock, final Pace.Second second) {
                seconds.add(second);
            }
        });
    }

    private void start(final Supplier<Around> around, final Recorder.Listener listener) {
        recorder = new Recorder(NAMES, around, () -> { }, listener, trouble::set, () -> computer);
        recorder.watcher().begin();
        watcher = clerk = computer.now();
    }

    @AfterEach
    void nothingWentWrong() {
        assertNull(trouble.get());
    }

    /** Lets time go by with the game at this. The watcher and the clerk get their turns at the moments they asked for. */
    private void pass(final long time, final Doing doing) {
        computer.doing = doing;
        final long until = computer.now() + time;
        while (computer.now() < until) {
            computer.pass(Math.max(0, Math.min(until, Math.min(watcher, clerk)) - computer.now()));
            if (computer.now() >= watcher) watcher = computer.now() + recorder.watcher().turn();
            if (computer.now() >= clerk) clerk = computer.now() + recorder.turn();
        }
    }

    private void picture(final long ms, final Doing doing) {
        recorder.picture().next();
        pass(ms * MS, doing);
    }

    private void smooth(final int pictures) {
        for (int i = 0; i < pictures; i++) picture(5, WORKS);
    }

    /** The clerk waits a second for Java's reports. */
    private void afterwards() {
        smooth(400);
    }

    /** What is found of one long picture between many short ones. */
    private Diary.Entry only(final Runnable hitch) {
        smooth(100);
        recorder.picture().next();
        hitch.run();
        afterwards();
        final List<Diary.Entry> entries = recorder.diary().entries();
        assertEquals(1, entries.size(), entries.toString());
        assertEquals(1, entries.getFirst().times());
        assertEquals(1, hitches.size());
        return entries.getFirst();
    }

    @Test
    void nothingToFindInASmoothRun() {
        smooth(500);
        afterwards();
        assertEquals(List.of(), recorder.diary().entries());
        assertEquals(List.of(), late);
        assertEquals(0, computer.looks(), "nobody is looked at while nothing is late");
        assertEquals(4, seconds.size());
        assertEquals(200, seconds.getLast().pictures());
    }

    @Test
    void workOnTheThreadItself() {
        final Diary.Entry entry = only(() -> pass(250 * MS, WORKS));
        assertEquals("testmod", entry.verdict().mod());
        assertEquals(Why.WORKING, entry.verdict().why());
        assertEquals(250 * MS, entry.longest());
        assertEquals(Thread.State.RUNNABLE, entry.example().state());
    }

    @Test
    void aLockThatAHelperHolds() {
        final Diary.Entry entry = only(() -> {
            pass(250 * MS, AT_A_LOCK);
            pass(MS, WORKS);
        });
        assertEquals(Why.LOCK, entry.verdict().why());
        assertEquals("Test helper #3", entry.verdict().holder());
        assertTrue(entry.example().holder().stack().length > 0, "what the holder was doing");
    }

    @Test
    void aWaitForAnotherThread() {
        assertEquals(Why.WAITING, only(() -> pass(250 * MS, WAITS)).verdict().why());
    }

    @Test
    void javaClearingItsMemory() {
        final Diary.Entry entry = only(() -> {
            pass(10 * MS, WORKS);
            computer.stop(200 * MS);
            pass(10 * MS, WORKS);
            final long end = computer.now() / MS - 10;
            recorder.pauses().heard(computer.now(), end - 200, end, "made up"); // its report comes a little later
        });
        assertEquals(Why.MEMORY, entry.verdict().why());
        assertEquals(200 * MS, entry.stopped());
    }

    /** What a full build server did to these tests when they ran on real threads: work that got no processor is nobody's work. */
    @Test
    void whoGetsNoProcessorIsNotBlamed() {
        final Diary.Entry entry = only(() -> {
            pass(20 * MS, WORKS);
            computer.starve(220 * MS);
            pass(10 * MS, WORKS);
        });
        assertEquals(Why.STARVED, entry.verdict().why());
        assertNull(entry.verdict().mod());
        assertEquals(1, entry.around().busy(), "the computer is known to be full");
    }

    /** Pictures of 5 ms, and every twenty-fifth is 10 ms longer: what a player calls "a bit choppy". */
    private List<Late> choppy(final Doing doing) {
        smooth(60);
        for (int i = 0; i < 12; i++) {
            picture(15, doing);
            smooth(24);
        }
        afterwards();
        assertEquals(12, late.size(), late.toString());
        assertEquals(12 * 10 * MS, extra());
        assertEquals(0, recorder.diary().hitches(Beat.Kind.PICTURE), "none of them is a standstill");
        return late;
    }

    private long time(final Why why) {
        return late.stream().mapToLong(l -> l.split.time(why)).sum();
    }

    private long extra() {
        return late.stream().mapToLong(l -> l.split.extra()).sum();
    }

    @Test
    void aLittleTooMuchWork() {
        final List<Late> found = choppy(WORKS);
        assertEquals(extra(), time(Why.WORKING), 100, found.toString());
        final long whose = found.stream().flatMap(l -> l.split.pieces().stream()).filter(p -> p.why() == Why.WORKING && "testmod".equals(p.mod())).mapToLong(Split.Piece::time).sum();
        assertTrue(10 * whose >= 8 * extra(), "the looks name " + 100 * whose / extra() + "%");
        assertTrue(seconds.size() >= 3 && seconds.stream().mapToInt(Pace.Second::late).sum() == 12, seconds.toString());
    }

    @Test
    void aLittleWaitForAnother() {
        final List<Late> found = choppy(WAITS);
        assertTrue(10 * time(Why.WAITING) >= 8 * extra(), found.toString());
        // What it can't tell must be unknown, never another cause.
        assertEquals(extra(), time(Why.WAITING) + time(Why.UNKNOWN), 100, found.toString());
    }

    @Test
    void aLockHeldForALittle() {
        final List<Late> found = choppy(AT_A_LOCK);
        assertTrue(10 * time(Why.LOCK) >= 8 * extra(), found.toString());
        assertEquals(extra(), time(Why.LOCK) + time(Why.UNKNOWN), 100, found.toString());
    }

    @Test
    void restingItFindsNothing() {
        recorder.rest(true);
        smooth(50);
        picture(200, WORKS);
        afterwards();
        assertEquals(List.of(), recorder.diary().entries());
        assertEquals(List.of(), late);
        assertEquals(List.of(), seconds);
        assertEquals(0, computer.looks());
        recorder.rest(false);
        only(() -> pass(250 * MS, WORKS)); // and awake again it finds the next one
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

    /** A profiler has Java stop all threads for each of its looks, a hundred times a second. On a full computer each stop takes long. */
    @Test
    void stopsThatAProfilerAsksFor() {
        computer.asker = "spark";
        final Diary.Entry entry = only(() -> {
            for (int i = 0; i < 30; i++) {
                computer.stop(8 * MS);
                pass(2 * MS, WORKS);
            }
        });
        assertEquals(240 * MS, entry.stopped());
        assertEquals(30, entry.stops());
        final Hitch hitch = hitches.getFirst();
        assertEquals(entry.stopped(), Span.within(hitch.standstills(), hitch.late().start(), hitch.late().end()), "the watcher noted each of them");
        assertEquals(Why.STANDSTILL, entry.verdict().why(), entry.toString());
        assertEquals("spark", entry.verdict().mod());
    }

    @Test
    void whatEachModCosts() {
        final AtomicReference<Costs.Table> table = new AtomicReference<>();
        smooth(20);
        assertTrue(recorder.costs(2, "here", table::set));
        assertFalse(recorder.costs(2, null, other -> trouble.set(new IllegalStateException("two at once"))), "one at a time");
        for (int i = 0; i < 300; i++) { // three seconds
            picture(8, WORKS);
            pass(2 * MS, WAITS);
        }
        assertTrue(table.get() != null, "the table came");
        assertTrue(table.get().looks() > 160, table.get().toString()); // two seconds in steps of 12 ms at most
        assertEquals("testmod", table.get().rows().getFirst().mod());
        assertEquals(10, table.get().frame(), 0.2);
        final String page = new Page(new Words(NAMES, ZoneOffset.UTC)).write(recorder.diary(), recorder.stutter(), 60, List.of(table.get()), System.currentTimeMillis());
        assertTrue(page.contains("What each mod costs") && page.contains("<td>Test Mod</td>"), page);
    }

    private String page() {
        return new Page(new Words(NAMES, ZoneOffset.UTC)).write(recorder.diary(), recorder.stutter(), 60, List.of(), System.currentTimeMillis());
    }

    /** Whatever goes wrong inside Snag, the game goes on, and whoever asks is told. */
    @Test
    void whenItBreaksItSaysSo() {
        start(() -> {
            throw new IllegalStateException("asked at a bad moment");
        }, (clock, hitch, verdict) -> {
            hitches.add(hitch);
            throw new OutOfMemoryError("made up");
        });
        picture(150, WORKS);
        afterwards(); // its first picture asks what went on around it, which fails, on the game's own thread
        assertInstanceOf(OutOfMemoryError.class, trouble.getAndSet(null));
        assertTrue(recorder.broken().contains("made up"));
        assertTrue(page().contains("Snag broke and stopped looking"), page());
        picture(100, WORKS);
        afterwards();
        assertEquals(1, hitches.size(), "it looks no more");
    }

    @Test
    void aBeatOnAnotherThreadStartsAfresh() throws InterruptedException {
        // the world's thread is a new one after each world that is opened; the time between is nobody's hitch
        recorder.world().next();
        pass(200 * MS, WORKS);
        final Thread other = new Thread(() -> recorder.world().next());
        other.start();
        other.join();
        pass(200 * MS, WORKS);
        recorder.world().next();
        pass(1_200 * MS, WORKS);
        assertEquals(0, recorder.diary().hitches(Beat.Kind.WORLD));
        recorder.world().next(); // the same thread as before now, so this one counts
        pass(1_200 * MS, WORKS);
        assertEquals(1, recorder.diary().hitches(Beat.Kind.WORLD));
    }
}
