package dev.acemagex.helve.api;

import java.util.Objects;
import org.jetbrains.annotations.ApiStatus;

/** Where another mod reaches Helve. Server thread only. */
public final class HelveApi {

    private static volatile Surfaces surfaces;

    private HelveApi() {
    }

    /** The things worked by hand in the world. */
    public static Surfaces surfaces() {
        final Surfaces s = surfaces;
        if (s == null) throw new IllegalStateException("Helve is not loaded yet (HelveApi was used before Helve's constructor ran)");
        return s;
    }

    /** Called once by Helve itself, from its constructor. Refuses any other caller, and a second call. */
    @ApiStatus.Internal
    public static synchronized void install(final Surfaces impl) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != HelveApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.helve")) {
            throw new IllegalStateException("HelveApi.install is Helve's own");
        }
        if (surfaces != null) throw new IllegalStateException("Helve's surfaces are already installed");
        surfaces = Objects.requireNonNull(impl, "surfaces");
    }
}
