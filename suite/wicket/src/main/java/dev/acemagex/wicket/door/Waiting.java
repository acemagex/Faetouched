package dev.acemagex.wicket.door;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** What has to wait until the player is in their world, in its order. Any thread may add to it. */
public final class Waiting<T> {

    private final List<T> things = new ArrayList<>();
    private boolean over;

    /** False once nothing waits any more: whoever asks then does it at once. */
    public synchronized boolean add(final T thing) {
        if (over) return false;
        things.add(thing);
        return true;
    }

    /** Lets all of it go. What comes in meanwhile still queues behind the rest. One that fails doesn't keep the others. */
    public void letGo(final Consumer<T> to, final Consumer<Throwable> failed) {
        while (true) {
            final List<T> batch;
            synchronized (this) {
                if (things.isEmpty()) {
                    over = true;
                    return;
                }
                batch = List.copyOf(things);
                things.clear();
            }
            for (final T t : batch) {
                try {
                    to.accept(t);
                } catch (final Throwable e) {
                    failed.accept(e);
                }
            }
        }
    }
}
