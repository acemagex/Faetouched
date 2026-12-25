package dev.acemagex.snag;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * What the game's threads hand to the clerk. Java's blocking queues take a lock that the clerk may hold while it waits for a
 * processor, and the game would wait with it: a hitch made by the tool that looks for them. This one never makes anybody wait.
 */
final class Pile<T> {

    private final ConcurrentLinkedQueue<T> queue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger size = new AtomicInteger();
    private final int most;

    Pile(final int most) {
        this.most = most;
    }

    /** Answers false when it is full; the thing is not taken then. */
    boolean add(final T thing) {
        if (size.incrementAndGet() > most) {
            size.decrementAndGet();
            return false;
        }
        queue.add(thing);
        return true;
    }

    /** The oldest one, or null when there is none. */
    T next() {
        final T thing = queue.poll();
        if (thing != null) size.decrementAndGet();
        return thing;
    }
}
