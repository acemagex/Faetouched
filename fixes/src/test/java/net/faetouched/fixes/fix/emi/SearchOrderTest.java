package net.faetouched.fixes.fix.emi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class SearchOrderTest {

    @Test
    void ticketsCountUpFromZero() {
        SearchOrder order = new SearchOrder();
        assertEquals(0L, order.take());
        assertEquals(1L, order.take());
        assertEquals(2L, order.take());
    }

    @Test
    void workersRunInTicketOrderWhateverOrderTheyStart() throws InterruptedException {
        SearchOrder order = new SearchOrder();
        int n = 6;
        long[] tickets = new long[n];
        for (int i = 0; i < n; i++) {
            tickets[i] = order.take();
        }
        List<Long> ran = Collections.synchronizedList(new ArrayList<>());
        List<Thread> threads = new ArrayList<>();
        // Start them newest first, so each must wait for the older ones.
        for (int i = n - 1; i >= 0; i--) {
            final long t = tickets[i];
            Thread thread = new Thread(() -> {
                assertTrue(order.await(t, 5_000L));
                ran.add(t);
                order.done(t);
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join(10_000L);
        }
        assertEquals(List.of(0L, 1L, 2L, 3L, 4L, 5L), ran);
    }

    @Test
    void aTicketNeverRunGivesWayAfterTheTimeout() {
        SearchOrder order = new SearchOrder();
        order.take(); // built, never run
        long second = order.take();
        long start = System.currentTimeMillis();
        assertFalse(order.await(second, 100L));
        assertTrue(System.currentTimeMillis() - start >= 90L);
        order.done(second);
        long third = order.take();
        assertTrue(order.await(third, 0L), "done() on a later ticket lets the following ones through");
    }

    @Test
    void doneNeverMovesBackwards() {
        SearchOrder order = new SearchOrder();
        long a = order.take();
        long b = order.take();
        long c = order.take();
        order.done(b);
        order.done(a);
        assertTrue(order.await(c, 0L));
    }
}
