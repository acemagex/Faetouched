package dev.acemagex.wicket.door;

import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** What has to wait until the player is in their world, in its order. Any thread may add to it. */
public final class Waiting<T> {

    private final Queue<T> things = new ArrayDeque<>();
    private boolean over;

    /** False once nothing waits any more: whoever asks then does it at once. */
    public synchronized boolean add(final T thing) {
        if (over) return false;
        things.add(thing);
        return true;
    }

    public synchronized int size() {
        return things.size();
    }

    /**
     * For a thread that reads ahead of the game: what it read before may still lie on the game's list of tasks and be about to
     * queue here. So this one goes through the same list, and gets its place behind it. Nothing waits any more by then: it is done.
     */
    public void addInTurn(final Executor game, final T thing, final Consumer<T> done) {
        game.execute(() -> {
            if (!add(thing)) done.accept(thing);
        });
    }

    /** Lets all of it go. What comes in meanwhile still queues behind the rest. One that fails doesn't keep the others. */
    public void letGo(final Consumer<T> to, final Consumer<Throwable> failed) {
        letSomeGo(to, failed, () -> true);
    }

    /** The same for one after the other, at least one, as long as {@code more} says so. True: nothing waits any more. */
    public boolean letSomeGo(final Consumer<T> to, final Consumer<Throwable> failed, final BooleanSupplier more) {
        do {
            final T t;
            synchronized (this) {
                t = things.poll();
                if (t == null) {
                    over = true;
                    return true;
                }
            }
            try {
                to.accept(t);
            } catch (final Throwable e) {
                failed.accept(e);
            }
        } while (more.getAsBoolean());
        return false;
    }
}
