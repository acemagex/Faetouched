package net.faetouched.fixes.fix.commonnetworking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

/**
 * Registers packets the way Common Network 1.0.21's queue does ({@code put} into one shared map, then a copy
 * into the handler's own once every writer is done) from many threads, and counts the packets missing from
 * the copy.
 */
class PacketQueueTest {

    private static final int THREADS = 8;
    /** Small maps, so a raced HashMap loses entries rather than looping in its tree code (seen at 5,000). */
    private static final int PER_THREAD = 200;
    private static final int ROUNDS = 1_000;
    /** {@link #lost}'s answer when a thread never came back from the map. */
    private static final int STUCK = -1;

    /** Packets missing after one round of {@link #THREADS} threads putting {@link #PER_THREAD} keys each, or {@link #STUCK}. */
    private static int lost(Map<Object, Object> queue) throws InterruptedException {
        final Object[][] keys = new Object[THREADS][PER_THREAD];
        final CountDownLatch start = new CountDownLatch(1);
        final Thread[] threads = new Thread[THREADS];
        for (int t = 0; t < THREADS; t++) {
            final Object[] mine = keys[t];
            for (int i = 0; i < PER_THREAD; i++) {
                mine[i] = new Object(); // identity hash, as the library's Class keys have
            }
            threads[t] = new Thread(() -> {
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                for (final Object key : mine) {
                    try {
                        queue.put(key, key);
                    } catch (RuntimeException e) {
                        // a raced HashMap can also throw; the packet is then missing and is counted below
                    }
                }
            });
            threads[t].setDaemon(true); // a thread looping in a raced HashMap must not keep the test JVM alive
            threads[t].start();
        }
        start.countDown();
        for (final Thread thread : threads) {
            thread.join(10_000);
            if (thread.isAlive()) {
                return STUCK;
            }
        }
        final Map<Object, Object> handler = new HashMap<>();
        handler.putAll(queue);
        int missing = 0;
        for (final Object[] mine : keys) {
            for (final Object key : mine) {
                if (handler.get(key) == null) {
                    missing++;
                }
            }
        }
        return missing;
    }

    @Test
    void theConcurrentQueueLosesNothing() throws InterruptedException {
        for (int round = 0; round < ROUNDS; round++) {
            assertEquals(0, lost(PacketQueue.concurrent(new HashMap<>())), "packets lost in round " + round);
        }
    }

    @Test
    void controlThePlainHashMapLosesPackets() throws InterruptedException {
        // Without this, a test whose threads never overlapped would pass for either map.
        int rounds = 0;
        int lost = 0;
        int stuck = 0;
        while (lost == 0 && stuck < 3 && rounds < ROUNDS) {
            final int result = lost(new HashMap<>());
            if (result == STUCK) {
                stuck++;
            } else {
                lost = result;
            }
            rounds++;
        }
        System.out.println("PacketQueueTest control: " + lost + " of " + THREADS * PER_THREAD
                + " packets lost from a plain HashMap in round " + rounds + " (" + stuck + " rounds stuck)");
        assertTrue(lost > 0, "a plain HashMap lost nothing in " + rounds + " rounds, so this test proves nothing");
    }

    @Test
    void entriesAlreadyQueuedAreKept() {
        assertEquals(Map.of("a", 1, "b", 2), PacketQueue.concurrent(new HashMap<>(Map.of("a", 1, "b", 2))));
    }
}
