package dev.acemagex.tendon.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code config/tendon-client.toml}. Internal. */
public final class ClientConfig {

    static final String FILE = "tendon-client.toml";
    static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue ENABLED;
    private static volatile boolean enabled = true;
    /** {@code /tendon on} and {@code off}: for this session, to compare with and without; the file is not touched. */
    private static volatile boolean switched = true;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ENABLED = b.comment("Whether creatures' legs are fitted to the ground they stand on. Only what is drawn changes.").define("enabled", true);
        SPEC = b.build();
    }

    private ClientConfig() {}

    static void refresh() {
        enabled = ENABLED.get();
    }

    static void switchTo(final boolean on) {
        switched = on;
    }

    static boolean enabledInFile() {
        return enabled;
    }

    public static boolean on() {
        return enabled && switched;
    }
}
