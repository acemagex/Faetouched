package dev.acemagex.wicket.start;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The castle's process, played by a small Java program that sleeps: whatever happens, none is left behind. */
class CastleTest {

    private final Sleeper maker = new Sleeper();
    private Castle castle = new Castle(60_000);

    @AfterEach
    void nothingIsLeft() {
        castle.end();
        until("a process was left behind", () -> maker.process == null || !maker.process.isAlive());
    }

    @Test
    void itStandsOnceItsServerSaysSoAndEndsWithoutAReason() {
        castle.begin(maker);
        until("no process", () -> maker.process != null);
        assertEquals(Castle.State.STARTING, castle.state());
        maker.port = OptionalInt.of(4711);
        until("it doesn't stand", () -> castle.state() == Castle.State.STANDS);
        assertEquals(4711, castle.port());
        castle.end();
        until("the process lives on", () -> !maker.process.isAlive());
        assertEquals(Castle.State.NONE, castle.state());
        assertEquals(0, maker.failures, "an end the game wanted is no failure");
    }

    @Test
    void aKilledCastleIsAFailureWithAReason() {
        maker.port = OptionalInt.of(1);
        castle.begin(maker);
        until("it doesn't stand", () -> castle.state() == Castle.State.STANDS);
        maker.process.destroyForcibly();
        until("nobody noticed", () -> maker.failures == 1);
        assertEquals(Castle.State.FAILED, castle.state());
        assertEquals(Castle.Why.ENDED, castle.why());
    }

    @Test
    void oneThatRestsIsStillThereWhenThePlayerComesBack() {
        assertFalse(castle.rest(), "there is none yet");
        maker.port = OptionalInt.of(4711);
        castle.begin(maker);
        until("it doesn't stand", () -> castle.state() == Castle.State.STANDS);
        assertTrue(castle.rest());
        castle.begin(maker);
        assertEquals(1, maker.made, "a second one beside the one that rests");
        assertEquals(Castle.State.STANDS, castle.state());
        assertTrue(maker.process.isAlive());
        castle.visited();
        assertFalse(castle.rests());
    }

    @Test
    void oneLostWhileItRestsIsNoFailureAndANewOneMayStart() {
        maker.port = OptionalInt.of(1);
        castle.begin(maker);
        until("it doesn't stand", () -> castle.state() == Castle.State.STANDS);
        castle.rest();
        maker.process.destroyForcibly();
        until("nobody noticed", () -> castle.state() == Castle.State.NONE);
        assertFalse(castle.rests());
        castle.begin(maker);
        until("no second", () -> maker.made == 2 && castle.state() == Castle.State.STANDS);
    }

    @Test
    void aWorldOpenedWhileItStartsLeavesNoProcess() throws InterruptedException {
        maker.gate = new CountDownLatch(1);
        castle.begin(maker);
        assertTrue(maker.reached.await(20, TimeUnit.SECONDS));
        castle.end();
        maker.gate.countDown();
        until("no process", () -> maker.process != null);
        until("the process lives on", () -> !maker.process.isAlive());
        assertEquals(Castle.State.NONE, castle.state());
    }

    @Test
    void aSecondStartWaitsUntilTheFirstHasLeftTheFolder() throws InterruptedException {
        maker.gate = new CountDownLatch(1);
        maker.port = OptionalInt.of(1);
        castle.begin(maker);
        assertTrue(maker.reached.await(20, TimeUnit.SECONDS));
        castle.end();
        castle.begin(maker);
        Thread.sleep(300);
        assertEquals(1, maker.entered.get(), "two starts at work in one folder");
        maker.gate.countDown();
        until("the second never stands", () -> castle.state() == Castle.State.STANDS);
        assertEquals(2, maker.entered.get());
        assertFalse(maker.two, "two processes at once");
    }

    @Test
    void anErrorOfJavasOwnIsAReasonToo() {
        maker.error = new NoClassDefFoundError("on purpose");
        castle.begin(maker);
        until("a dark button for ever", () -> castle.state() == Castle.State.FAILED);
        assertEquals(Castle.Why.NOT_STARTED, castle.why());
    }

    @Test
    void oneThatNeverStandsIsGivenUp() {
        castle = new Castle(300);
        castle.begin(maker);
        until("it waits for ever", () -> castle.state() == Castle.State.FAILED);
        assertEquals(Castle.Why.TOO_SLOW, castle.why());
        until("the process lives on", () -> !maker.process.isAlive());
    }

    @Test
    void oneThatCannotStartSaysSoAndMayBeTriedAgain() {
        maker.broken = true;
        castle.begin(maker);
        until("nobody noticed", () -> maker.failures == 1);
        assertEquals(Castle.Why.NOT_STARTED, castle.why());
        maker.broken = false;
        maker.port = OptionalInt.of(1);
        castle.end();
        castle.begin(maker);
        until("it doesn't stand", () -> castle.state() == Castle.State.STANDS);
    }

    @Test
    void theNextWaitsUntilTheLastIsGone() {
        maker.port = OptionalInt.of(1);
        castle.begin(maker);
        until("it doesn't stand", () -> castle.state() == Castle.State.STANDS);
        castle.end();
        castle.begin(maker);
        until("no second", () -> maker.made == 2);
        assertFalse(maker.two, "two at once in one folder");
    }

    /** Sleeps for a minute at most, so that even a broken test leaves nothing behind for long. */
    static final class Sleep {
        public static void main(final String[] a) throws InterruptedException {
            Thread.sleep(60_000);
        }
    }

    private static final class Sleeper implements Castle.Maker {
        volatile Process process;
        volatile OptionalInt port = OptionalInt.empty();
        volatile int failures;
        volatile int made;
        volatile boolean broken;
        volatile boolean two;
        volatile Error error;
        final AtomicInteger entered = new AtomicInteger();
        volatile CountDownLatch gate = new CountDownLatch(0);
        final CountDownLatch reached = new CountDownLatch(1);

        @Override
        public Process start() throws Exception {
            entered.incrementAndGet();
            reached.countDown();
            gate.await();
            if (error != null) throw error;
            if (broken) throw new IllegalStateException("broken on purpose");
            two |= Optional.ofNullable(process).map(Process::isAlive).orElse(false);
            process = new ProcessBuilder(List.of(Launch.java(Path.of(System.getProperty("java.home"))).toString(), "-cp", System.getProperty("java.class.path"), Sleep.class.getName())).start();
            made++;
            return process;
        }

        @Override
        public OptionalInt ready() {
            return port;
        }

        @Override
        public void failed(final Castle.Why why, final Throwable cause) {
            failures++;
        }
    }

    private static void until(final String orElse, final BooleanSupplier done) {
        final long end = System.nanoTime() + 30_000_000_000L;
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, orElse);
            try {
                Thread.sleep(10);
            } catch (final InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
