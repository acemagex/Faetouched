package dev.acemagex.helve.api.client;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import org.jetbrains.annotations.ApiStatus;

/** What another mod may ask Helve on a player's own computer. Client thread only. Since 0.6.0. */
public final class HelveClientApi {

    private static volatile BooleanSupplier fanOpen;
    private static volatile BooleanSupplier pressTaken;

    private HelveClientApi() {
    }

    /** Whether this player has a fan open, whoever opened it. It stands around the crosshair: draw nothing of your own there meanwhile. */
    public static boolean fanOpen() {
        final BooleanSupplier now = fanOpen;
        return now != null && now.getAsBoolean();
    }

    /**
     * True once a fan has used the right button's present press, until the end of the client tick in which it comes up: it
     * picked or closed one, was let go to choose what can't be picked so, or was down as one closed for any other reason. A press
     * may begin before the fan of an earlier one has come: a mod that counts presses of its own asks this at the end of each
     * tick, after Helve (a listener of low priority), and forgets a press that is taken.
     */
    public static boolean pressTaken() {
        final BooleanSupplier now = pressTaken;
        return now != null && now.getAsBoolean();
    }

    /** Called once by Helve itself. Refuses any other caller, and a second call. */
    @ApiStatus.Internal
    public static synchronized void install(final BooleanSupplier open, final BooleanSupplier taken) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != HelveClientApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.helve.client")) {
            throw new IllegalStateException("HelveClientApi.install is Helve's own");
        }
        if (pressTaken != null) throw new IllegalStateException("Helve's client is already installed");
        fanOpen = Objects.requireNonNull(open, "open");
        pressTaken = Objects.requireNonNull(taken, "taken");
    }
}
