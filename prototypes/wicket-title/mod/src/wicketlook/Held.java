package wicketlook;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * World Preview's maker, held for a while at its beginning, and how many pictures the player sees until it is done. The pictures are
 * counted and no time is judged, so a busy computer can't change the answer.
 */
public final class Held {
    private static final AtomicInteger DRAWN = new AtomicInteger();
    private static volatile long next;
    private static volatile int before;
    private static long since;
    private static volatile boolean runs;
    /** Of the last one that was held. */
    static volatile int pictures = -1;
    static volatile long ms;

    private Held() {}

    /** The next making is held for so long, and only that one. */
    static void next(long millis) {
        pictures = -1;
        next = millis;
    }
    static boolean runs() { return runs; }
    static void picture() { DRAWN.incrementAndGet(); }

    /** On the maker's own thread, as the end is. */
    public static void begins() {
        long hold = next;
        if (hold == 0) return;
        next = 0;
        before = DRAWN.get();
        since = System.nanoTime();
        runs = true;
        try { Thread.sleep(hold); } catch (InterruptedException x) { throw new IllegalStateException(x); }
    }
    public static void ends() {
        if (!runs) return;
        pictures = DRAWN.get() - before;
        ms = (System.nanoTime() - since) / 1_000_000;
        runs = false;
    }
}
