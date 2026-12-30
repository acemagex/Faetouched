package net.faetouched.fixes.fix.chunksfadein;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Fix {@code chunksfadein_far_land_shaders}: whether Chunks Fade In is switched off in its own settings file.
 *
 * <p>Asked while Mixin selects its configs, before any class of that mod may be loaded, so the file is read and not the
 * mod's settings class. Only a clear "false" counts as off: without the file, or with one that can't be read, Chunks
 * Fade In keeps all its patches.
 */
public final class ModSwitch {

    private static final String FILE = "chunksfadein.properties";
    private static final String SWITCH = "mod-enabled";

    private ModSwitch() {
    }

    public static boolean isOff(Path configFolder) {
        final Path file = configFolder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            return false;
        }
        final Properties settings = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            settings.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
        return "false".equalsIgnoreCase(settings.getProperty(SWITCH, "").trim());
    }
}
