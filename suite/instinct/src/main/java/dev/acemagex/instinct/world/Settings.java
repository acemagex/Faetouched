package dev.acemagex.instinct.world;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/instinct-server.toml}: what a server gives to the way-finding of all its creatures together, over what each one's
 * body file says. Read into fields as NeoForge loads or reloads it, so nothing asks the config in a tick.
 */
public final class Settings {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue TIME;
    private static final ModConfigSpec.DoubleValue PRECISION;
    private static volatile double time = 1;
    private static volatile double precision = 1;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("way_finding");
        TIME = b.comment("Milliseconds of each tick (a tick has 50) that all creatures together may look for ways in. With less, a long look",
                "takes more ticks, and a creature walks on meanwhile by the best way it has found so far.").defineInRange("milliseconds", 1.0, 0.05, 20.0);
        PRECISION = b.comment("How well creatures look for their ways: 1 for as well as each one's own file says. With less a look costs less, a way may",
                "be a little longer than it need be, and in mazes and caves they sooner give up and go only as near as they came.",
                "At 0.25 looks take a little over half the time, and one way in a hundred is no longer found.").defineInRange("precision", 1.0, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    private Settings() {
    }

    public static void register(final IEventBus bus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "instinct-server.toml");
        bus.addListener(ModConfigEvent.Loading.class, e -> read(e.getConfig()));
        bus.addListener(ModConfigEvent.Reloading.class, e -> read(e.getConfig()));
    }

    private static void read(final ModConfig config) {
        if (config.getSpec() != SPEC) return;
        time = TIME.get();
        precision = PRECISION.get();
    }

    /** Whether the server has read its file. */
    static boolean loaded() {
        return SPEC.isLoaded();
    }

    /** Milliseconds of a tick for all looks for ways together. */
    static double time() {
        return time;
    }

    /** The share of its own precision that each creature gets. */
    static double precision() {
        return precision;
    }
}
