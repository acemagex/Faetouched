package dev.acemagex.cantrip;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlWriter;
import dev.acemagex.cantrip.engine.Settings;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.concurrent.locks.ReentrantLock;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The first start with no {@code config/cantrip-server.toml} yet. What it says is what the engine goes by without it.
 * Every settings file of the suite has such a test: suite/AGENTS.md says why.
 */
class CantripConfigTest {

    @AfterEach
    void unload() {
        CantripConfig.SPEC.acceptConfig(null);
    }

    @Test
    void aFirstStartWritesAFileThatReadsBackCorrect() throws Exception {
        // as FML's ConfigTracker does it: an empty config is corrected, which asks every setting's check about null
        final CommentedConfig made = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        CantripConfig.SPEC.correct(made);
        final String text = new TomlWriter().writeToString(made);
        final CommentedConfig read = TomlFormat.instance().createParser().parse(text);
        assertTrue(CantripConfig.SPEC.isCorrect(read), "a default that its own check refuses:\n" + text);
        accept(read);
        CantripConfig.onLoad(loading(CantripConfig.SPEC, CantripConfig.FILE));
        assertEquals(Settings.DEFAULTS, CantripConfig.current());
        assertEquals(10, CantripConfig.castBuffer());
    }

    /** FML's own record of a loaded file is package-private. */
    private static void accept(final CommentedConfig read) throws Exception {
        final var make = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        make.setAccessible(true);
        CantripConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(read, null, null));
    }

    /** What FML tells the mod once the file is loaded. */
    private static ModConfigEvent loading(final IConfigSpec spec, final String file) throws Exception {
        final var make = ModConfig.class.getDeclaredConstructor(ModConfig.Type.class, IConfigSpec.class, ModContainer.class, String.class, ReentrantLock.class);
        make.setAccessible(true);
        return new ModConfigEvent.Loading(make.newInstance(ModConfig.Type.SERVER, spec, null, file, new ReentrantLock()));
    }
}
