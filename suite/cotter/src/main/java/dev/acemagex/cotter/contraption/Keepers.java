package dev.acemagex.cotter.contraption;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Who keeps the values of placed blocks: Qualia where it is installed, else nobody. Its class here is named only in
 * {@code META-INF/cotter/common-hooks.properties} and loaded by that name, so nothing else needs Qualia.
 */
public final class Keepers {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String FILE = "META-INF/cotter/common-hooks.properties";
    private static final String QUALIA = "qualia";

    private static volatile Keeper current;

    private Keepers() {
    }

    /** Null for nobody. */
    @Nullable
    static Keeper current() {
        return current;
    }

    /** @param loaded whether a mod is installed, by id */
    public static void load(final Predicate<String> loaded) {
        if (!loaded.test(QUALIA)) return;
        final Properties hooks = new Properties();
        try (InputStream in = Keepers.class.getClassLoader().getResourceAsStream(FILE)) {
            hooks.load(Objects.requireNonNull(in, FILE));
            current = (Keeper) Class.forName(hooks.getProperty(QUALIA), true, Keepers.class.getClassLoader()).getDeclaredConstructor().newInstance();
            LOG.info("Cotter: placed blocks keep Qualia's values on contraptions");
        } catch (final IOException | ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.error("Cotter: loading what knows Qualia failed; blocks on contraptions lose their values", e);
        }
    }
}
