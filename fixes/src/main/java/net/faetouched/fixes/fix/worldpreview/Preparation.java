package net.faetouched.fixes.fix.worldpreview;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;

import net.faetouched.fixes.core.FixesMixinPlugin;

/**
 * Fix {@code world_preview_no_standstill}: the making of the stand-in for one map. World Preview did it on another thread, and the
 * game's own thread waited for it, so the picture stood still. Here the page's method ends where it would begin to wait, and runs
 * once more when the stand-in is made.
 *
 * <p>Nothing is done side by side that came one after the other before: the next map's data is read, and the map is put away, only
 * when the making is over. Mods keep what belongs to the data read last in fields of their own, so two at once would mix them up.
 */
public final class Preparation {

    /** The one that was begun last, until its map is drawn or put away. World Preview has one worker for all of its pages. */
    private static final AtomicReference<Preparation> LAST = new AtomicReference<>();

    private final CompletableFuture<Void> made = new CompletableFuture<>();
    private volatile Thread maker;
    private volatile boolean begun;
    private volatile boolean drawn;
    private volatile boolean putAway;
    private Object kept;

    /** Whether a stand-in is being made right now. */
    public static boolean runs() {
        final Preparation last = LAST.get();
        return last != null && !last.made.isDone();
    }

    /** For the reading of the next map's data, in the background: until no stand-in is being made any more. */
    public static void waitForTheLast() {
        final Preparation last = LAST.get();
        if (last != null) {
            last.waitFor();
        }
    }

    /**
     * World Preview puts away what it has. What is still being made can't be stopped, so this waits until it is there; its map is
     * not drawn any more. The maker puts away what was there before it, and doesn't wait for itself.
     */
    public static void putAwayTheLast() {
        final Preparation last = LAST.get();
        if (last == null || last.maker == Thread.currentThread()) {
            return;
        }
        last.putAway = true;
        last.waitFor();
        LAST.compareAndSet(last, null);
    }

    /** Whether the page's method was left in its middle, and will run once more. */
    public boolean isAwaited() {
        return begun && !drawn;
    }

    /** Whether this is the method's second run. */
    public boolean isDrawn() {
        return drawn;
    }

    /** Begins it, by {@code start}. The second time it is there already. */
    public CompletableFuture<Void> make(Runnable making, Function<Runnable, CompletableFuture<Void>> start) {
        if (begun) {
            return made;
        }
        begun = true;
        LAST.set(this);
        try {
            start.apply(() -> {
                maker = Thread.currentThread();
                try {
                    making.run();
                    made.complete(null);
                } catch (Throwable e) {
                    made.completeExceptionally(e);
                }
            });
        } catch (RuntimeException e) {
            made.completeExceptionally(e);
        }
        return made;
    }

    /** What the first run has worked out and handed to the maker. The second run takes the same object. */
    @SuppressWarnings("unchecked")
    public <T> T once(Supplier<T> work) {
        if (kept == null) {
            kept = work.get();
        }
        return (T) kept;
    }

    /** The second run, by {@code game}, as soon as the stand-in is made. If none was begun there is nothing more to do. */
    public CompletableFuture<Void> thenDraw(Runnable draw, Executor game) {
        if (!begun) {
            return CompletableFuture.completedFuture(null);
        }
        return made.handleAsync((nothing, failure) -> {
            LAST.compareAndSet(this, null);
            if (putAway) {
                if (failure != null) {
                    FixesMixinPlugin.LOG.warn("Fix world_preview_no_standstill: a map that was put away meanwhile could not be made", failure);
                }
                return null;
            }
            if (failure != null) {
                // as if the page had waited for it: World Preview says that its setup failed
                throw new CompletionException(failure);
            }
            drawn = true;
            draw.run();
            return null;
        }, game);
    }

    private void waitFor() {
        made.handle((nothing, failure) -> null).join();
    }
}
