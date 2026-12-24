package dev.acemagex.helve.api;

import java.util.Objects;
import org.jetbrains.annotations.ApiStatus;

/** Where another mod reaches Helve. Server thread only. */
public final class HelveApi {

    private static volatile Surfaces surfaces;
    private static volatile Fans fans;

    private HelveApi() {
    }

    /** The things worked by hand in the world. */
    public static Surfaces surfaces() {
        return loaded(surfaces);
    }

    /** Rings of choices for one player. */
    public static Fans fans() {
        return loaded(fans);
    }

    private static <T> T loaded(final T t) {
        if (t == null) throw new IllegalStateException("Helve is not loaded yet (HelveApi was used before Helve's constructor ran)");
        return t;
    }

    /** Called once by Helve itself, from its constructor. Refuses any other caller, and a second call. */
    @ApiStatus.Internal
    public static synchronized void install(final Surfaces impl, final Fans theFans) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != HelveApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.helve")) {
            throw new IllegalStateException("HelveApi.install is Helve's own");
        }
        if (surfaces != null) throw new IllegalStateException("Helve's surfaces are already installed");
        fans = Objects.requireNonNull(theFans, "fans");
        surfaces = Objects.requireNonNull(impl, "surfaces");
    }
}
