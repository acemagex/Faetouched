package dev.acemagex.cantrip.world;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.function.Predicate;
import org.slf4j.Logger;

/**
 * Finds the {@link Driver} of a mod that is there: the class {@code META-INF/cantrip/common-hooks.properties} names for it,
 * which no code of Cantrip's names ({@code tools/suite.js}, rule 4, checks the file).
 */
public final class DriverHook {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String FILE = "META-INF/cantrip/common-hooks.properties";

    private DriverHook() {
    }

    /** {@link Driver#NONE} where {@code loaded} knows none of the mods the file names. Asks nothing of that mod yet: it may
     *  not have loaded. */
    public static Driver load(final Predicate<String> loaded) {
        final Properties hooks = new Properties();
        final ClassLoader ours = DriverHook.class.getClassLoader();
        try (InputStream in = ours.getResourceAsStream(FILE)) {
            if (in != null) hooks.load(in);
        } catch (final IOException | RuntimeException e) {
            LOG.error("Cantrip: reading {} failed; every creature is taken as driven by its own goals", FILE, e);
        }
        for (final String mod : hooks.stringPropertyNames()) {
            if (!loaded.test(mod)) continue;
            try {
                final Driver driver = (Driver) Class.forName(hooks.getProperty(mod), true, ours).getDeclaredConstructor().newInstance();
                LOG.info("Cantrip: {} hook loaded (whose creatures are told, not moved)", mod);
                return driver;
            } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
                LOG.error("Cantrip: loading the {} hook failed; every creature is taken as driven by its own goals", mod, e);
            }
        }
        return Driver.NONE;
    }
}
