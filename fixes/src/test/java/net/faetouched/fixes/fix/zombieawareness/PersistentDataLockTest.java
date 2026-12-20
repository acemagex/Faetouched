package net.faetouched.fixes.fix.zombieawareness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * Drives a {@code HashMap<UUID, Object>} the way Zombie Awareness 1.21.0-1.13.2's
 * {@code getPersistentData} does ({@code containsKey}, {@code put} if absent, {@code get}) from many threads,
 * as world generation does when it saves spawned mobs, and counts the times {@code get} comes back null.
 */
class PersistentDataLockTest {

    private static final int THREADS = 8;
    private static final int PER_THREAD = 20_000;
    private static final int ROUNDS = 10;

    /** Zombie Awareness's getPersistentData, with the map in place of its static field. */
    private static Object getPersistentData(HashMap<UUID, Object> map, UUID id) {
        if (!map.containsKey(id)) {
            map.put(id, new Object());
        }
        return map.get(id);
    }

    /** Nulls seen over {@link #ROUNDS} rounds of {@link #THREADS} threads each looking up fresh ids. */
    private static int nullsSeen(Function<HashMap<UUID, Object>, Function<UUID, Object>> lookup) throws InterruptedException {
        final AtomicInteger nulls = new AtomicInteger();
        for (int round = 0; round < ROUNDS; round++) {
            final HashMap<UUID, Object> map = new HashMap<>();
            final Function<UUID, Object> get = lookup.apply(map);
            final CountDownLatch start = new CountDownLatch(1);
            final Thread[] threads = new Thread[THREADS];
            for (int t = 0; t < THREADS; t++) {
                threads[t] = new Thread(() -> {
                    try {
                        start.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                    for (int i = 0; i < PER_THREAD; i++) {
                        try {
                            if (get.apply(UUID.randomUUID()) == null) {
                                nulls.incrementAndGet();
                            }
                        } catch (RuntimeException e) {
                            // an unlocked HashMap can also throw mid-resize; count it as a failed lookup
                            nulls.incrementAndGet();
                        }
                    }
                });
                threads[t].setDaemon(true); // a thread looping in a raced HashMap must not keep the test JVM alive
                threads[t].start();
            }
            start.countDown();
            for (final Thread thread : threads) {
                thread.join();
            }
        }
        return nulls.get();
    }

    @Test
    void underTheLockNoLookupComesBackNull() throws InterruptedException {
        final int nulls = nullsSeen(map -> id -> PersistentDataLock.locked(() -> getPersistentData(map, id)));
        assertEquals(0, nulls, "lookups that came back null under the lock");
    }

    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void controlWithoutTheLockIsMeasured() throws InterruptedException {
        // An unlocked HashMap raced this way can, rarely, loop for ever; the timeout keeps the build from hanging.
        // The race this fix closes. Timing decides whether it shows on a given machine and run, so this
        // records the count instead of asserting it. With the lock taken out of PersistentDataLock.locked,
        // underTheLockNoLookupComesBackNull failed in 5 of 5 builds (B-170, 2026-12-13).
        final int nulls = nullsSeen(map -> id -> getPersistentData(map, id));
        System.out.println("PersistentDataLockTest control: " + nulls + " null lookups without the lock");
    }

    @Test
    void lockedReturnsTheCallsResult() {
        final Object value = new Object();
        assertSame(value, PersistentDataLock.locked(() -> value));
    }
}
