package dev.acemagex.knack.api;

import java.util.Objects;
import org.jetbrains.annotations.ApiStatus;

/** Knack's services. Since 0.1.0. */
public final class KnackApi {

    private static volatile Services services;

    private KnackApi() {
    }

    /** Either side. */
    public static Knacks knacks() {
        return services().knacks();
    }

    /** The server writes; either side reads. */
    public static KnackRunning running() {
        return services().running();
    }

    /** Server. */
    public static KnackCosts costs() {
        return services().costs();
    }

    /** Called once by Knack itself, from its constructor; refuses any other caller and a second call. */
    @ApiStatus.Internal
    public static synchronized void install(final Services impl) {
        final Class<?> caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).getCallerClass();
        if (caller.getModule() != KnackApi.class.getModule() || !caller.getPackageName().equals("dev.acemagex.knack")) {
            throw new IllegalStateException("KnackApi.install is Knack's own");
        }
        if (services != null) throw new IllegalStateException("Knack's services are already installed");
        services = Objects.requireNonNull(impl, "services");
    }

    private static Services services() {
        final Services s = services;
        if (s == null) throw new IllegalStateException("Knack is not loaded yet (KnackApi was used before Knack's constructor ran)");
        return s;
    }

    /** What Knack installs. Implemented by Knack only; it gains methods in releases. */
    @ApiStatus.Internal
    public interface Services {
        Knacks knacks();

        KnackRunning running();

        KnackCosts costs();
    }
}
