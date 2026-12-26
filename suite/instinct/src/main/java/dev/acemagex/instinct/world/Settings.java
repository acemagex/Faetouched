package dev.acemagex.instinct.world;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/instinct-server.toml}: what a server gives to the way-finding of all its creatures together, over what each one's
 * body file says. NeoForge keeps what it read, and reads it again once the file is another: what is asked for here is always as it is now.
 */
public final class Settings {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue TIME;
    private static final ModConfigSpec.DoubleValue PRECISION;
    /** What the file said before a row tried other values. */
    private static double[] were;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("way_finding");
        TIME = b.comment("Milliseconds of each tick (a tick has 50) that all creatures together may look for ways in. With less, a long look",
                "takes more ticks, and a creature walks on meanwhile by the best way it has found so far.").defineInRange("milliseconds", 1.0, 0.05, 5.0);
        PRECISION = b.comment("How well creatures look for their ways: 1 for as well as each one's own file says. With less a look costs less, a way may",
                "be a little longer than it need be, and in mazes and caves they sooner give up and go only as near as they came.",
                "At 0.25 looks take half to two thirds of the time, and one way in a hundred is no longer found.").defineInRange("precision", 1.0, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    private Settings() {
    }

    public static void register(final ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC, "instinct-server.toml");
    }

    /** Whether the server has read its file. */
    static boolean loaded() {
        return SPEC.isLoaded();
    }

    /** Milliseconds of a tick for all looks for ways together. */
    static double time() {
        return loaded() ? TIME.getAsDouble() : 1;
    }

    /** The share of its own precision that each creature gets. */
    static double precision() {
        return loaded() ? PRECISION.getAsDouble() : 1;
    }

    /** For a row: other values, as if somebody had saved them in the file, until {@link #back}. */
    static void tries(final double milliseconds, final double share) {
        if (were == null) were = new double[] {time(), precision()};
        saves(milliseconds, share);
    }

    static void back() {
        if (were != null) saves(were[0], were[1]);
        were = null;
    }

    private static void saves(final double milliseconds, final double share) {
        TIME.set(milliseconds);
        PRECISION.set(share);
        SPEC.save();
    }
}
