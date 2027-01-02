package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.client.Apart;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.CrashReport;
import net.minecraft.ReportedException;
import net.minecraft.client.Minecraft;
import net.minecraft.server.WorldStem;
import net.minecraft.world.level.storage.LevelStorageSource;

/**
 * A chosen world's data is read while the castle goes on. The game's own way stays as it is, with all that other mods do in it:
 * only its two pages of words are left out, and where it would stand still until the data is there, pictures and ticks go on
 * within the wait. The game does the same with its picture of a world's land.
 *
 * <p>What the game would do on its own thread meanwhile, finding the data and then each mod's step with it, goes to a thread of
 * Wicket's ({@link Apart}): those steps follow each other without a pause, so the pictures between them would be none.
 */
public final class Reading {

    /** What the player chose is being opened for the door, by the game's own way. */
    private static boolean quiet;
    /** The castle goes on within the wait. */
    private static boolean waits;
    /** Given up while its data was read. The game can't be told to stop in between, so it is let go at the next step. */
    private static boolean unwanted;

    private Reading() {
    }

    /** From here on the game's way is a quiet one, until {@link #end}. */
    static void begin() {
        quiet = true;
        unwanted = false;
    }

    static void end() {
        quiet = false;
    }

    /** Nothing else may be opened meanwhile. */
    static boolean waits() {
        return waits;
    }

    /** Asked for each of the game's pages without a question: whether the castle stays in view instead. */
    public static boolean unseen() {
        if (!quiet || !Choosing.IT.isAsked()) return false;
        final Minecraft mc = Minecraft.getInstance();
        // a question that was just answered
        if (mc.screen != null) mc.setScreen(null);
        return true;
    }

    private static boolean mayGoOn() {
        return quiet && !waits && Choosing.IT.isAsked();
    }

    /** The game begins to read, with {@code game} for the steps that it does itself. */
    public static <R> CompletableFuture<R> read(final Executor game, final Function<Executor, CompletableFuture<R>> reading) {
        if (mayGoOn() && Apart.isOn()) return Apart.read(() -> reading.apply(Apart.steps()));
        Apart.settle(Minecraft.getInstance());
        return reading.apply(game);
    }

    /** True: the wait is over, and the castle went on in it. False: the game waits as it always did. */
    public static boolean goesOn(final Minecraft mc, final BooleanSupplier done) {
        // one that was given up may have failed to be read, and this is another
        unwanted = false;
        if (!mayGoOn()) return false;
        waits = true;
        try {
            final Method picture = Minecraft.class.getDeclaredMethod("runTick", boolean.class);
            picture.setAccessible(true);
            // a game that is closed meanwhile draws no more, but what was begun needs its thread to come to an end
            while (!done.getAsBoolean() && mc.isRunning()) picture.invoke(mc, true);
        } catch (final InvocationTargetException e) {
            // the game's way would take it for a fault in the world's data
            final Throwable t = e.getCause();
            mc.delayCrash(t instanceof ReportedException r ? r.getReport() : CrashReport.forThrowable(t, "The castle, while a world was read"));
        } catch (final ReflectiveOperationException e) {
            Sessions.LOG.error("Wicket: the castle can't go on while a world is read", e);
        } finally {
            waits = false;
        }
        mc.managedBlock(done);
        unwanted = !Choosing.IT.isAsked() || !mc.isRunning();
        return true;
    }

    /** The data is read. True: nobody waits for it any more, and it is closed. */
    public static boolean dropped(final LevelStorageSource.LevelStorageAccess access, final WorldStem stem) {
        if (!unwanted) return false;
        unwanted = false;
        end();
        stem.close();
        access.safeClose();
        return true;
    }
}
