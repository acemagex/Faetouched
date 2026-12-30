package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlWriter;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The first start with no {@code config/helve-client.toml} yet.
 * Every settings file of the suite has such a test: suite/AGENTS.md says why.
 */
class ClientConfigTest {

    @AfterEach
    void unload() {
        ClientConfig.SPEC.acceptConfig(null);
    }

    @Test
    void aFirstStartWritesAFileThatReadsBackCorrect() throws Exception {
        // as FML's ConfigTracker does it: an empty config is corrected, which asks every setting's check about null
        final CommentedConfig made = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        ClientConfig.SPEC.correct(made);
        final String text = new TomlWriter().writeToString(made);
        final CommentedConfig read = TomlFormat.instance().createParser().parse(text);
        assertTrue(ClientConfig.SPEC.isCorrect(read), "a default that its own check refuses:\n" + text);
        accept(read);
        assertEquals(ClientConfig.Place.PART, ClientConfig.WORDS.get());
        assertEquals(2.5, ClientConfig.ZOOM.get());
        assertTrue(ClientConfig.EASE.get());
        assertEquals(ClientConfig.Sheet.WORLD, ClientConfig.PAGE.get());
    }

    /** FML's own record of a loaded file is package-private. */
    private static void accept(final CommentedConfig read) throws Exception {
        final var make = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        make.setAccessible(true);
        ClientConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(read, null, null));
    }
}
