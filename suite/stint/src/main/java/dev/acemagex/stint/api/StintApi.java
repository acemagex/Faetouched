package dev.acemagex.stint.api;

import java.util.Objects;
import net.minecraft.server.MinecraftServer;

/** Stint's services, for system mods. Installed once by Stint at construction; a call before that throws. */
public final class StintApi {

    private static Services services;

    private StintApi() {
    }

    public static Stints stints() {
        return get().stints();
    }

    public static StintRecords records(final MinecraftServer server) {
        return get().records(Objects.requireNonNull(server, "server"));
    }

    /** Stint's workpiece block (since 0.7.0). */
    public static Workpieces workpieces() {
        return get().workpieces();
    }

    /** Stints recorded and played again (since 0.25.0). */
    public static Recordings recordings() {
        return get().recordings();
    }

    /** Stint's own, once. */
    public static synchronized void install(final Services impl) {
        if (services != null) throw new IllegalStateException("StintApi is installed once, by Stint");
        services = Objects.requireNonNull(impl, "impl");
    }

    private static synchronized Services get() {
        if (services == null) throw new IllegalStateException("Stint is not loaded yet");
        return services;
    }

    /** What Stint installs. Only Stint implements it. */
    public interface Services {
        Stints stints();

        StintRecords records(MinecraftServer server);

        /** Since 0.7.0. */
        Workpieces workpieces();

        /** Since 0.25.0. */
        Recordings recordings();
    }
}
