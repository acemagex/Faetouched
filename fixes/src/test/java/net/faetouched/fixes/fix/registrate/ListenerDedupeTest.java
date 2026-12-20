package net.faetouched.fixes.fix.registrate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ListenerDedupeTest {

    private static final Object P = "NORMAL";
    private final Object busA = new Object();
    private final Object busB = new Object();

    @BeforeEach
    void reset() {
        ListenerDedupe.reset();
    }

    @Test
    void theSameListenerTwiceIsARepeat() {
        Consumer<Object> listener = e -> { };
        assertTrue(ListenerDedupe.firstTime(busA, String.class, P, listener));
        assertFalse(ListenerDedupe.firstTime(busA, String.class, P, listener));
        assertEquals(1, ListenerDedupe.dropped());
    }

    @Test
    void anotherBusEventOrListenerIsNot() {
        Consumer<Object> listener = e -> { };
        assertTrue(ListenerDedupe.firstTime(busA, String.class, P, listener));
        assertTrue(ListenerDedupe.firstTime(busB, String.class, P, listener));
        assertTrue(ListenerDedupe.firstTime(busA, Integer.class, P, listener));
        Consumer<Object> other = e -> { };
        assertTrue(ListenerDedupe.firstTime(busA, String.class, P, other));
        assertEquals(0, ListenerDedupe.dropped());
    }

    @Test
    void anotherPriorityIsNot() {
        Consumer<Object> listener = e -> { };
        assertTrue(ListenerDedupe.firstTime(busA, String.class, P, listener));
        assertTrue(ListenerDedupe.firstTime(busA, String.class, "HIGH", listener));
        assertEquals(0, ListenerDedupe.dropped());
    }

    /** Identity, not equals: two listeners that compare equal are still two listeners. */
    @Test
    void equalButDistinctListenersAreBothKept() {
        List<String> one = new ArrayList<>();
        List<String> two = new ArrayList<>();
        assertEquals(one, two);
        assertTrue(ListenerDedupe.firstTime(busA, String.class, P, one));
        assertTrue(ListenerDedupe.firstTime(busA, String.class, P, two));
    }

    /** A queue flushed twice at once from two threads still lets each listener through exactly once. */
    @Test
    void concurrentFlushesLetEachListenerThroughOnce() throws InterruptedException {
        List<Object> queue = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            queue.add(new Object());
        }
        AtomicInteger passed = new AtomicInteger();
        Runnable flush = () -> {
            for (Object listener : queue) {
                if (ListenerDedupe.firstTime(busA, String.class, P, listener)) {
                    passed.incrementAndGet();
                }
            }
        };
        Thread t1 = new Thread(flush);
        Thread t2 = new Thread(flush);
        t1.start();
        t2.start();
        t1.join();
        t2.join();
        assertEquals(1000, passed.get());
        assertEquals(1000, ListenerDedupe.dropped());
    }
}
