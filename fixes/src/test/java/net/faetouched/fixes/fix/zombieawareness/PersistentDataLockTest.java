package net.faetouched.fixes.fix.zombieawareness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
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

    /** How long the control may run: a thread still going then is taken to loop in the raced map. */
    private static final long CONTROL_LIMIT_MS = 30_000;

    /**
     * Nulls seen over {@link #ROUNDS} rounds of {@link #THREADS} threads each looking up fresh ids; empty if a thread
     * was still running after {@code limitMs} (0: wait for as long as it takes).
     */
    private static OptionalInt nullsSeen(long limitMs, Function<HashMap<UUID, Object>, Function<UUID, Object>> lookup) throws InterruptedException {
        final long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(limitMs);
        final AtomicBoolean stop = new AtomicBoolean();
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
                    for (int i = 0; i < PER_THREAD && !stop.get(); i++) {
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
                if (limitMs == 0) {
                    thread.join();
                    continue;
                }
                final long leftMs = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (leftMs > 0) {
                    thread.join(leftMs);
                }
                if (thread.isAlive()) {
                    stop.set(true); // the threads that do not loop in the map end here; one that does cannot be stopped
                    return OptionalInt.empty();
                }
            }
        }
        return OptionalInt.of(nulls.get());
    }

    @Test
    void underTheLockNoLookupComesBackNull() throws InterruptedException {
        final int nulls = nullsSeen(0, map -> id -> PersistentDataLock.locked(() -> getPersistentData(map, id))).getAsInt();
        assertEquals(0, nulls, "lookups that came back null under the lock");
    }

    @Test
    void controlWithoutTheLockIsMeasured() throws InterruptedException {
        // The race this fix closes. Timing decides whether it shows on a given machine and run, so this
        // records the count instead of asserting it. An unlocked HashMap raced this way can, rarely, loop for
        // ever: that is the race showing too, so it is recorded and fails nothing. With the lock taken out of PersistentDataLock.locked,
        // underTheLockNoLookupComesBackNull failed in 5 of 5 builds (B-170, 2026-12-13).
        final OptionalInt nulls = nullsSeen(CONTROL_LIMIT_MS, map -> id -> getPersistentData(map, id));
        System.out.println("PersistentDataLockTest control: " + (nulls.isPresent()
                ? nulls.getAsInt() + " null lookups without the lock"
                : "a lookup without the lock was still running after " + CONTROL_LIMIT_MS + " ms"));
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    void aLookupThatNeverReturnsIsRecordedNotWaitedFor() throws InterruptedException {
        final CountDownLatch never = new CountDownLatch(1);
        final OptionalInt nulls = nullsSeen(200, map -> id -> {
            try {
                never.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return id;
        });
        never.countDown();
        assertTrue(nulls.isEmpty(), "a lookup that never returned was counted as finished");
    }

    @Test
    void lockedReturnsTheCallsResult() {
        final Object value = new Object();
        assertSame(value, PersistentDataLock.locked(() -> value));
    }
}
