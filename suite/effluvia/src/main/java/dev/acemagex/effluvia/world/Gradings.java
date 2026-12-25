package dev.acemagex.effluvia.world;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Predicate;
import org.slf4j.Logger;

/**
 * Who knows the grades of gas: Qualia where it is installed, else nobody. Its class here is named only in
 * {@code META-INF/effluvia/common-hooks.properties} and loaded by that name, so nothing else needs Qualia.
 */
public final class Gradings {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String FILE = "META-INF/effluvia/common-hooks.properties";
    private static final String QUALIA = "qualia";

    private static volatile StackGrading current = StackGrading.UNKNOWN;

    private Gradings() {
    }

    public static StackGrading current() {
        return current;
    }

    /** Before any world is loaded: the levels and the saved tables keep the one they began with. */
    public static void use(final StackGrading grading) {
        current = Objects.requireNonNull(grading);
    }

    /** @param loaded whether a mod is installed, by id */
    public static void load(final Predicate<String> loaded) {
        if (!loaded.test(QUALIA)) {
            return;
        }
        final Properties hooks = new Properties();
        try (InputStream in = Gradings.class.getClassLoader().getResourceAsStream(FILE)) {
            hooks.load(Objects.requireNonNull(in, FILE));
            use((StackGrading) Class.forName(hooks.getProperty(QUALIA), true, Gradings.class.getClassLoader()).getDeclaredConstructor().newInstance());
            LOG.info("Effluvia: gas carries Qualia's values");
        } catch (final IOException | ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.error("Effluvia: loading what knows Qualia failed; gas carries no values", e);
        }
    }
}
