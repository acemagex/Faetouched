package net.faetouched.fixes.fix.distanthorizons;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;

/**
 * Whether Distant Horizons makes far land by itself, as its settings file says.
 *
 * <p>Asked while Mixin selects its configs, before any class of that mod may be loaded, so the file is read and not the
 * mod's settings. Only a clear "DISABLED" counts as off: without the file (Distant Horizons then writes one with its
 * land making on), or with one that can't be read, the answer is no.
 */
public final class LandMaking {

    static final String FILE = "DistantHorizons.toml";
    static final String PLAN = "common.worldGenerator.generatorPlan";
    static final String OFF = "DISABLED";

    private LandMaking() {
    }

    public static boolean isOff(Path configFolder) {
        final Path file = configFolder.resolve(FILE);
        if (!Files.isRegularFile(file)) {
            return false;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            final UnmodifiableConfig settings = new TomlParser().parse(reader);
            return settings.get(PLAN) instanceof String plan && OFF.equalsIgnoreCase(plan.trim());
        } catch (IOException | ParsingException e) {
            return false;
        }
    }
}
