package dev.acemagex.wicket.client;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

/**
 * A thread of Wicket's own for the reading of a world's data: finding it, and what each mod then does with it, one step after the
 * other as on the game's own thread. So the castle goes on meanwhile. A server does these steps off the game's thread too, whenever
 * the data of an open world is read anew.
 *
 * <p>One thread for the whole life of the game and never a second: the steps rely on their order, and some mods keep something for
 * every thread they ran on.
 */
public final class Apart {

    private static final Executor ONE = Executors.newSingleThreadExecutor(r -> {
        final Thread t = new Thread(r, "Wicket world reader");
        t.setDaemon(true);
        return t;
    });
    private static volatile boolean used;

    private Apart() {
    }

    /** False: the player wants it done the game's own way. */
    public static boolean isOn() {
        return WicketConfig.SPEC.isLoaded() && WicketConfig.READ_APART.get();
    }

    /** Where the steps go, in their order. */
    public static Executor steps() {
        return ONE;
    }

    /** Begins a reading there. What fails in it comes out as from the game's own. */
    public static <R> CompletableFuture<R> read(final Supplier<CompletableFuture<R>> reading) {
        used = true;
        return CompletableFuture.supplyAsync(reading, ONE).thenCompose(f -> f);
    }

    /** Before anything is read in the game's own way: a step of a reading that was given up may still be at work, and two at once would mix. */
    public static void settle(final Minecraft mc) {
        if (!used) return;
        final CompletableFuture<Void> over = CompletableFuture.runAsync(() -> { }, ONE);
        mc.managedBlock(over::isDone);
    }
}
