package net.faetouched.fixes.fix.emi;

/**
 * A ticket queue for fix {@code emi_search_order}: EMI starts one search thread per keystroke, and
 * EMI++ 2.1.0 regroups the shared result at the end of every one of them, stale ones included, with
 * no lock. Running the threads one at a time, in the order they were created, means the newest
 * search always writes last.
 *
 * <p>Each worker takes a ticket when it is built (EMI builds them under a lock, so tickets follow the
 * keystrokes), waits until every earlier ticket is done, runs, then marks its ticket done. A worker
 * that waits longer than {@link #MAX_WAIT_MS} goes ahead anyway, so a worker that was built but never
 * run can't stall every later search.
 */
public final class SearchOrder {

    /** The queue EMI's search workers share. */
    public static final SearchOrder INSTANCE = new SearchOrder();

    /** How long a worker waits for earlier ones before going ahead anyway. */
    public static final long MAX_WAIT_MS = 5_000L;

    private final Object lock = new Object();
    private long nextTicket;
    private long serving;

    /** Takes the next ticket; call once per worker, when it is built. */
    public long take() {
        synchronized (lock) {
            return nextTicket++;
        }
    }

    /**
     * Waits until every ticket before {@code ticket} is done, or {@code maxWaitMs} has passed.
     *
     * @return true if it was this ticket's turn, false if the wait timed out or was interrupted
     */
    public boolean await(long ticket, long maxWaitMs) {
        final long deadline = System.nanoTime() + maxWaitMs * 1_000_000L;
        synchronized (lock) {
            while (serving < ticket) {
                final long leftMs = (deadline - System.nanoTime()) / 1_000_000L;
                if (leftMs <= 0L) {
                    return false;
                }
                try {
                    lock.wait(leftMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return true;
        }
    }

    /** Marks {@code ticket} done and wakes the waiting workers; never moves backwards. */
    public void done(long ticket) {
        synchronized (lock) {
            if (serving <= ticket) {
                serving = ticket + 1L;
            }
            lock.notifyAll();
        }
    }
}
