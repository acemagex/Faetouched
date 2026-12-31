package net.faetouched.fixes.fix.rhino;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

/** A factory and its context point at each other, as Rhino's do. */
class OwnedPerThreadTest {

    private static final class Factory {
        final ThreadLocal<Context> current;

        Factory(Function<Supplier<Context>, ThreadLocal<Context>> kind) {
            current = kind.apply(() -> new Context(this));
        }
    }

    private record Context(Factory factory) {
    }

    /** Makes a factory, uses it on this thread and lets go of it. */
    private static WeakReference<Factory> usedAndLeft(Function<Supplier<Context>, ThreadLocal<Context>> kind) {
        Factory factory = new Factory(kind);
        assertSame(factory, factory.current.get().factory());
        return new WeakReference<>(factory);
    }

    private static boolean goes(WeakReference<?> thing) throws InterruptedException {
        for (int i = 0; i < 50 && thing.get() != null; i++) {
            System.gc();
            Thread.sleep(10);
        }
        return thing.get() == null;
    }

    @Test
    void theContextsGoWithTheirFactory() throws InterruptedException {
        assertTrue(goes(usedAndLeft(OwnedPerThread::new)));
    }

    @Test
    void controlJavasOwnKeepsThem() throws InterruptedException {
        assertFalse(goes(usedAndLeft(ThreadLocal::withInitial)), "then the fix is not needed");
    }

    @Test
    void aThreadKeepsItsContextWhileTheFactoryIsUsed() throws InterruptedException {
        Factory factory = new Factory(OwnedPerThread::new);
        WeakReference<Context> mine = new WeakReference<>(factory.current.get());
        int id = System.identityHashCode(mine.get());
        System.gc();
        Thread.sleep(50);
        System.gc();
        assertEquals(id, System.identityHashCode(factory.current.get()), "a new one was made though nobody left");
        assertSame(mine.get(), factory.current.get());
    }

    @Test
    void eachThreadHasItsOwnAndAnEndedOneLeavesNothing() throws InterruptedException {
        Factory factory = new Factory(OwnedPerThread::new);
        AtomicReference<Context> other = new AtomicReference<>();
        Thread thread = new Thread(() -> other.set(factory.current.get()));
        thread.start();
        thread.join();
        assertNotSame(other.get(), factory.current.get());
        assertEquals(1, ((OwnedPerThread<Context>) factory.current).size());
    }

    @Test
    void aContextCanBeSetAndTakenAway() {
        Factory factory = new Factory(OwnedPerThread::new);
        Context first = factory.current.get();
        Context given = new Context(factory);
        factory.current.set(given);
        assertSame(given, factory.current.get());
        factory.current.remove();
        assertNotSame(first, factory.current.get());
        assertEquals(1, ((OwnedPerThread<Context>) factory.current).size());
    }
}
