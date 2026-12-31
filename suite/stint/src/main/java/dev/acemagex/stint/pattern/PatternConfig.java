package dev.acemagex.stint.pattern;

import java.nio.file.Path;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Stint's server config, {@code config/stint-server.toml} (a world's serverconfig copy overrides it): where the pattern
 * editor writes its files (docs/pattern-editor.md), and whether there are golems ({@link dev.acemagex.stint.golem.Switch}). Read only while a server runs.
 */
public final class PatternConfig {

    public static final String FILE = "stint-server.toml";
    public static final String DEFAULT_FOLDER = "kubejs/data";
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.ConfigValue<String> FOLDER;
    private static final ModConfigSpec.ConfigValue<String> NAMESPACE;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("patterns");
        FOLDER = b.comment("The data folder /stint pattern save writes in, from the game's folder: one that is loaded as a data pack.",
                "The default is the one KubeJS loads. A pattern pack:ember goes to <folder>/pack/stint/pattern/ember.json.")
                .define("folder", DEFAULT_FOLDER);
        NAMESPACE = b.comment("The namespace a pattern named without one is given (\"ember\" becomes \"<namespace>:ember\").",
                "Empty: a pattern must be named with its namespace.")
                .define("namespace", "");
        b.pop();
        dev.acemagex.stint.golem.Switch.define(b);
        SPEC = b.build();
    }

    private PatternConfig() {
    }

    /** The folder as the config names it. */
    public static String folder() {
        return FOLDER.get();
    }

    public static Path path() {
        return FMLPaths.GAMEDIR.get().resolve(folder());
    }

    public static String namespace() {
        return NAMESPACE.get();
    }
}
