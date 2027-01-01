package dev.acemagex.qualia.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.core.concurrent.SynchronizedConfig;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlWriter;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.fml.config.IConfigSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code config/qualia-client.toml} loaded as FML 4.0.45's {@code ConfigTracker} loads it (read in the jar): for a missing
 * file, {@code createDefaultConfig} lets the spec correct an empty in-memory config and {@code writeConfig} writes it with
 * a TomlWriter (REPLACE_ATOMIC); a file that is there is read, checked with {@code isCorrect}, corrected and written when
 * it is not; then the spec accepts the loaded config and the Loading event fires, which runs {@code refresh()}.
 *
 * The headless server never registers a client config, so before this test nothing exercised these steps before a
 * player's game did: Qualia 0.6.0's first build defined {@code tint} with {@code List.of}, whose {@code contains(null)}
 * threw in {@code correct} on the first launch, failed the config's load and broke every client config after it (the
 * author's crash of 2026-12-03).
 */
class ClientConfigTest {

    @AfterEach
    void unload() {
        ClientConfig.SPEC.acceptConfig(null);
    }

    /** {@code createDefaultConfig}, then {@code writeConfig}: what a first launch does. */
    static Path firstLoad(final Path dir) {
        final SynchronizedConfig defaults = new SynchronizedConfig(InMemoryCommentedFormat.defaultInstance(), java.util.LinkedHashMap::new);
        defaults.bulkCommentedUpdate((final CommentedConfig c) -> ClientConfig.SPEC.correct(c));
        final Path file = dir.resolve("qualia-client.toml");
        new TomlWriter().write(defaults, file, WritingMode.REPLACE_ATOMIC);
        return file;
    }

    static CommentedConfig read(final Path file) throws Exception {
        try (Reader r = Files.newBufferedReader(file)) {
            return TomlFormat.instance().createParser().parse(r);
        }
    }

    /** A file that is there: read, checked, corrected and written back if wrong, as {@code loadConfig} does. */
    static CommentedConfig load(final Path file) throws Exception {
        final CommentedConfig c = read(file);
        if (!ClientConfig.SPEC.isCorrect(c)) {
            ClientConfig.SPEC.correct(c);
            new TomlWriter().write(c, file, WritingMode.REPLACE_ATOMIC);
        }
        return c;
    }

    /**
     * The spec accepts the loaded config, as {@code ModConfig.setConfig} does before the Loading event. ILoadedConfig is
     * sealed and its one implementation, FML's LoadedConfig record, is package-private: built by reflection (its
     * {@code save()}, which needs the ModConfig, is never called here).
     */
    static void accept(final CommentedConfig c) throws Exception {
        final Class<?> loaded = Class.forName("net.neoforged.fml.config.LoadedConfig");
        final java.lang.reflect.Constructor<?> make = loaded.getDeclaredConstructor(CommentedConfig.class, Path.class, net.neoforged.fml.config.ModConfig.class);
        make.setAccessible(true);
        ClientConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(c, null, null));
    }

    @Test
    void theFirstLaunchWritesAFileThatReadsBackCorrect(@TempDir final Path dir) throws Exception {
        final Path file = firstLoad(dir);
        assertTrue(Files.exists(file));
        final CommentedConfig c = read(file);
        assertTrue(ClientConfig.SPEC.isCorrect(c), Files.readString(file));
        assertEquals(Boolean.TRUE, c.get("tint"));
        assertEquals(Boolean.TRUE, c.get("recolour"));
        assertEquals(Integer.valueOf(32), c.get("particle_distance"));
        assertEquals(Boolean.TRUE, c.get("recipe_viewer"), "0.8.0's switch, written at a first launch");
        // and the mixin plugin, which reads the file as text before any config system runs, finds mixins on
        assertTrue(dev.acemagex.qualia.mixin.MixinSwitch.read(dir).enabled());
    }

    @Test
    void anEmptyFileIsCorrected(@TempDir final Path dir) throws Exception {
        final Path file = dir.resolve("qualia-client.toml");
        Files.writeString(file, "");
        final CommentedConfig c = load(file);
        assertTrue(ClientConfig.SPEC.isCorrect(c));
        assertEquals(Boolean.TRUE, c.get("tint"));
        assertTrue(ClientConfig.SPEC.isCorrect(read(file)));
    }

    @Test
    void aWrongOrMissingTintIsCorrectedToTheDefault(@TempDir final Path dir) throws Exception {
        final Path file = dir.resolve("qualia-client.toml");
        // a 0.6 file's string values, "wash" among them, are corrected to the boolean default (suite/qualia/docs/look-tints.md)
        for (final String old : new String[] {"wash", "model", "off", "rainbow"}) {
            Files.writeString(file, "look = true\ntint = \"" + old + "\"\n");
            assertEquals(Boolean.TRUE, load(file).get("tint"), old);
        }
        Files.writeString(file, "look = false\n");
        final CommentedConfig c = load(file);
        assertEquals(Boolean.TRUE, c.get("tint"));
        assertEquals(Boolean.FALSE, c.get("look"), "a value that is right is kept");
    }

    @Test
    void refreshReadsTheLoadedValues(@TempDir final Path dir) throws Exception {
        final Path file = dir.resolve("qualia-client.toml");
        Files.writeString(file, "look = true\ntint = false\nrecolour = false\nparticle_distance = 12\nrecipe_viewer = false\nfleece = false\n");
        accept(load(file));
        ClientConfig.refresh();
        assertFalse(ClientConfig.recipeViewer());
        assertFalse(ClientConfig.fleece());
        assertFalse(ClientConfig.tint());
        assertFalse(ClientConfig.recolour());
        assertEquals(12, ClientConfig.particleDistance());
        // the switch over all looks stops the fleece too
        Files.writeString(file, "look = false\nfleece = true\n");
        accept(load(file));
        ClientConfig.refresh();
        assertFalse(ClientConfig.fleece());
        // back to the defaults for the other tests
        accept(read(firstLoad(dir)));
        ClientConfig.refresh();
        assertTrue(ClientConfig.tint());
        assertTrue(ClientConfig.fleece());
    }

    @Test
    void aHalfSavedFileIsRecreatedWithTheDefaults(@TempDir final Path dir) throws Exception {
        // the author's play stop (2026-12-03): the file watcher read "recolour = f" mid-edit. ConfigTracker.loadConfig
        // catches the ParsingException, backs the file up, deletes it, writes the defaults (setupConfigFile) and loads
        // those, then fires Reloading: refresh() reads the defaults and nothing throws
        final Path file = dir.resolve("qualia-client.toml");
        Files.writeString(file, "look = true\ntint = true\nrecolour = f\n");
        boolean parseFailed = false;
        try {
            read(file);
        } catch (final com.electronwill.nightconfig.core.io.ParsingException e) {
            parseFailed = true;
            Files.copy(file, dir.resolve("qualia-client-1.toml.bak"));
            Files.delete(file);
        }
        assertTrue(parseFailed, "a half-typed boolean does not parse");
        firstLoad(dir);
        accept(read(file));
        ClientConfig.refresh();
        assertTrue(ClientConfig.recolour(), "the defaults, the half edit gone");
        assertTrue(Files.readString(dir.resolve("qualia-client-1.toml.bak")).contains("recolour = f"), "the half edit is in the backup");
    }

    @Test
    void refreshNeverThrows() {
        // with no config accepted, every get() throws "Cannot get config value before config is loaded": refresh keeps
        // the values in force and logs once instead of breaking the mod state
        ClientConfig.SPEC.acceptConfig(null);
        final boolean before = ClientConfig.tint();
        ClientConfig.refresh();
        assertEquals(before, ClientConfig.tint());
    }

    @Test
    void aGuardedListenerNeverThrows() {
        final boolean[] ran = {false};
        QualiaClient.guard("a test listener", () -> {
            ran[0] = true;
            throw new IllegalStateException("boom");
        });
        assertTrue(ran[0]);
        QualiaClient.guard("a linkage failure", () -> {
            throw new NoClassDefFoundError("a missing class");
        });
    }
}
