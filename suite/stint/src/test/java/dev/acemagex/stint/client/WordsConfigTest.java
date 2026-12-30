package dev.acemagex.stint.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * The first start with no {@code config/stint-client.toml} yet.
 * Every settings file of the suite has such a test: suite/AGENTS.md says why.
 */
class WordsConfigTest {

    @AfterEach
    void unload() {
        WordsConfig.SPEC.acceptConfig(null);
    }

    @Test
    void aFirstStartWritesAFileThatReadsBackCorrect() throws Exception {
        // as FML's ConfigTracker does it: an empty config is corrected, which asks every setting's check about null
        final CommentedConfig made = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        WordsConfig.SPEC.correct(made);
        final String text = new TomlWriter().writeToString(made);
        final CommentedConfig read = TomlFormat.instance().createParser().parse(text);
        assertTrue(WordsConfig.SPEC.isCorrect(read), "a default that its own check refuses:\n" + text);
        accept(read);
        assertTrue(WordsConfig.SHOW.get());
        assertFalse(WordsConfig.SIZE_KNOWN.get(), "a new player is told how to change the chip");
    }

    /** FML's own record of a loaded file is package-private. */
    private static void accept(final CommentedConfig read) throws Exception {
        final var make = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        make.setAccessible(true);
        WordsConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(read, null, null));
    }
}
