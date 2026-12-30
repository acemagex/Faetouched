package dev.acemagex.snag;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.snag.judge.Hitch;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Look;
import dev.acemagex.snag.look.Senses;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * That Snag's two threads start, look and judge on the real computer. It waits until things have happened and never asks how long they
 * took or what the verdict is, so a full computer only makes it slower. The limit is there for a test that hangs.
 */
@Timeout(value = 5, unit = TimeUnit.MINUTES, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ThreadsTest {

    private static final long LONG_ENOUGH = 100_000_000L;

    @Test
    void theyLookAndTheyJudge() throws InterruptedException {
        final AtomicInteger looks = new AtomicInteger();
        final AtomicReference<Throwable> trouble = new AtomicReference<>();
        final BlockingQueue<Hitch> judged = new LinkedBlockingQueue<>();
        final Recorder recorder = new Recorder(RecorderTest.NAMES, () -> Around.NOTHING, () -> { }, (clock, hitch, verdict) -> judged.add(hitch), trouble::set, () -> new Senses.Real() {
            @Override
            public Look look(final Thread thread, final long now) {
                final Look look = super.look(thread, now);
                looks.incrementAndGet();
                return look;
            }
        });
        recorder.start();
        try {
            recorder.picture().next();
            final long began = System.nanoTime();
            while (looks.get() < 10 || System.nanoTime() - began < LONG_ENOUGH) Thread.onSpinWait();
            recorder.picture().next();
            final Hitch hitch = judged.take();
            assertTrue(hitch.late().length() >= LONG_ENOUGH);
            assertTrue(hitch.looks().size() >= 9, hitch.looks().size() + " looks kept"); // the picture may end while the last is on its way
            assertTrue(hitch.looks().stream().allMatch(l -> Arrays.stream(l.stack()).anyMatch(line -> line.getClassName().equals(ThreadsTest.class.getName()))), "they show this thread");
        } finally {
            recorder.stop();
        }
        assertNull(trouble.get());
    }
}
