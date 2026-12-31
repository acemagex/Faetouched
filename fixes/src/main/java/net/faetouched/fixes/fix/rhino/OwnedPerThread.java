package net.faetouched.fixes.fix.rhino;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * One value per thread, as {@code ThreadLocal.withInitial}, but the values belong to this object and go with it. Java's own
 * keeps a value for as long as its thread lives if the value leads back to the {@code ThreadLocal}. Rhino's contexts do, so
 * every set of scripts ever loaded stayed on the threads that run for the whole game.
 */
public final class OwnedPerThread<T> extends ThreadLocal<T> {

    private record Owned<T>(WeakReference<Thread> thread, T value) {
        boolean isFor(Thread other) {
            return thread.refersTo(other);
        }

        boolean isOver() {
            Thread t = thread.get();
            return t == null || !t.isAlive();
        }
    }

    private final ThreadLocal<WeakReference<T>> quick = new ThreadLocal<>();
    /** Holds the values. Guarded by itself; read only when a thread asks for the first time. */
    private final List<Owned<T>> owned = new ArrayList<>();
    private final Supplier<? extends T> make;

    public OwnedPerThread(Supplier<? extends T> make) {
        this.make = make;
    }

    @Override
    public T get() {
        WeakReference<T> mine = quick.get();
        T value = mine == null ? null : mine.get();
        if (value == null) {
            value = make.get();
            set(value);
        }
        return value;
    }

    @Override
    public void set(T value) {
        remove();
        synchronized (owned) {
            owned.add(new Owned<>(new WeakReference<>(Thread.currentThread()), value));
        }
        quick.set(new WeakReference<>(value));
    }

    /** Also lets go of the values of threads that have ended, as Java does when a thread ends. */
    @Override
    public void remove() {
        Thread me = Thread.currentThread();
        synchronized (owned) {
            owned.removeIf(o -> o.isFor(me) || o.isOver());
        }
        quick.remove();
    }

    int size() {
        synchronized (owned) {
            return owned.size();
        }
    }
}
