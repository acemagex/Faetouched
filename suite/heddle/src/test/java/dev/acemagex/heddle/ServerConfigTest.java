package dev.acemagex.heddle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlWriter;
import dev.acemagex.heddle.input.InputSettings;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The first start with no {@code config/heddle-server.toml} yet. What it says is what Heddle goes by without it.
 * Every settings file of the suite has such a test: suite/AGENTS.md says why.
 */
class ServerConfigTest {

    @AfterEach
    void unload() {
        ServerConfig.SPEC.acceptConfig(null);
    }

    @Test
    void aFirstStartWritesAFileThatReadsBackCorrect() throws Exception {
        // as FML's ConfigTracker does it: an empty config is corrected, which asks every setting's check about null
        final CommentedConfig made = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        ServerConfig.SPEC.correct(made);
        final String text = new TomlWriter().writeToString(made);
        final CommentedConfig read = TomlFormat.instance().createParser().parse(text);
        assertTrue(ServerConfig.SPEC.isCorrect(read), "a default that its own check refuses:\n" + text);
        accept(read);
        ServerConfig.refresh();
        assertEquals(InputSettings.DEFAULT, ServerConfig.inputSettings());
        assertEquals(10, ServerConfig.unusedUsePerSecond());
        assertEquals(3, ServerConfig.timedBurst());
        assertEquals(0.5, ServerConfig.timedSlack());
        assertEquals(20, ServerConfig.timedGraceTicks());
        assertFalse(ServerConfig.mobGuessYields());
        assertEquals(8, ServerConfig.holdsPerPlayer());
        assertEquals(32, ServerConfig.holdsPerServer());
        assertEquals(1, ServerConfig.holdMargin());
    }

    /** FML's own record of a loaded file is package-private. */
    private static void accept(final CommentedConfig read) throws Exception {
        final var make = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        make.setAccessible(true);
        ServerConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(read, null, null));
    }
}
