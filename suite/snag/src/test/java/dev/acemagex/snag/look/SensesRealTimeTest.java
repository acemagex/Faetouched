package dev.acemagex.snag.look;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** What Snag reads from the computer, against the real clock. No build runs it, only {@code realTimeTest} on a quiet PC (docs/how-it-judges.md, "Tests"). */
@Tag("real-time")
class SensesRealTimeTest {

    private static final long MS = 1_000_000L;

    /** Copying a big piece of memory can't be interrupted, so everybody waits for it. On a full computer a thread without a processor does the same. */
    @Test
    void theWaitForTheLastThreadCounts() throws InterruptedException {
        final Stops stops = Stops.open();
        assumeTrue(stops.known(), "this Java keeps no count of its stops");
        final AtomicBoolean over = new AtomicBoolean();
        final byte[] from = new byte[32 << 20];
        final byte[] to = new byte[32 << 20];
        final Thread slow = new Thread(() -> {
            while (!over.get()) System.arraycopy(from, 0, to, 0, from.length);
        }, "slow to halt");
        slow.setDaemon(true);
        slow.start();
        Thread.sleep(100);
        final long[] me = {Thread.currentThread().threadId()};
        final long stood = stops.time();
        long asked = 0;
        for (int i = 0; i < 40; i++) {
            final long began = System.nanoTime();
            Beat.THREADS.getThreadInfo(me, 10);
            asked += System.nanoTime() - began;
        }
        over.set(true);
        final long took = stops.time() - stood;
        assertTrue(2 * took > asked && took < 2 * asked, took + " of " + asked + " ns"); // so the unit is right too, and nothing is counted twice
    }

    /** Java's own figure would say 0 or 16 ms for each of these. */
    @Test
    void howLongAThreadRanIsKnownForAShortTime() {
        Beat.prepare();
        assumeTrue(Cycles.known(), "only Windows tells");
        final Cycles cycles = new Cycles();
        long worked = 0;
        long slept = 0;
        for (int i = 0; i < 20; i++) {
            final long a = cycles.now();
            final long until = System.nanoTime() + 3 * MS;
            while (System.nanoTime() < until) Thread.onSpinWait();
            final long b = cycles.now();
            LockSupport.parkNanos(3 * MS);
            worked += Cycles.nanos(b - a);
            slept += Cycles.nanos(cycles.now() - b);
        }
        assertTrue(worked > 20 * 3 * MS / 2 && worked < 20 * 3 * MS * 11 / 10, worked + " ns of 60 ms at work");
        assertTrue(slept < worked / 5, slept + " ns of 60 ms or more asleep");
    }

    /** What the drawing thread pays for each picture while Snag records. */
    @Test
    void aBeatCostsNextToNothing() {
        Beat.prepare();
        final Beat beat = Beat.picture(new Senses.Real(), () -> Around.NOTHING, late -> { }, second -> { });
        long best = Long.MAX_VALUE;
        for (int round = 0; round < 20; round++) {
            final long began = System.nanoTime();
            for (int i = 0; i < 5_000; i++) {
                beat.turnTo(Beat.Part.MOVING);
                beat.turnTo(Beat.Part.BETWEEN);
                beat.turnTo(Beat.Part.DRAWING);
                beat.next();
            }
            best = Math.min(best, (System.nanoTime() - began) / 5_000);
        }
        System.out.println("Snag: one picture costs the drawing thread " + best + " ns");
        assertTrue(best < 20_000, best + " ns a picture");
    }
}
