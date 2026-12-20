package dev.acemagex.stint.api.client;

import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Objects;

/** Stint's client services. Installed once by Stint's client entry; client thread only. */
public final class StintClientApi {

    private static Services services;

    private StintClientApi() {
    }

    public static ClientRecords records() {
        return get().records();
    }

    /** Sends an act on a step to the server, coded by the step type's own codec (a live session's by its mechanic's, Stint 0.9.0); the server refuses it unless the step type takes client acts. */
    public static <A> void act(final TargetIdentity target, final String step, final A act) {
        get().act(Objects.requireNonNull(target, "target"), Objects.requireNonNull(step, "step"), Objects.requireNonNull(act, "act"));
    }

    public static synchronized void install(final Services impl) {
        if (services != null) throw new IllegalStateException("StintClientApi is installed once, by Stint");
        services = Objects.requireNonNull(impl, "impl");
    }

    private static synchronized Services get() {
        if (services == null) throw new IllegalStateException("Stint's client is not loaded");
        return services;
    }

    /** What Stint's client installs. Only Stint implements it. */
    public interface Services {
        ClientRecords records();

        void act(TargetIdentity target, String step, Object act);
    }
}
