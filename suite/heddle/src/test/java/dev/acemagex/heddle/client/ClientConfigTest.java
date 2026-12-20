package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * {@code config/heddle-client.toml} loaded as FML's {@code ConfigTracker} loads it, as Qualia's ClientConfigTest does
 * (the suite's rule after Qualia 0.6.0's first-launch crash: every config gets a first-load test): for a missing file the
 * spec corrects an empty config, which asks each setting's validator about null, and the defaults are written; a file
 * that is there is read, checked with {@code isCorrect} and corrected when it is not; then the spec accepts it and
 * {@code refresh()} reads it. Heddle 0.7.2's first build defined {@code cue_draw} with {@code defineInList} and
 * {@code List.of}, which throws on null: the review caught it before any launch.
 */
class ClientConfigTest {

    @AfterEach
    void unload() {
        ClientConfig.SPEC.acceptConfig(null);
    }

    /** What a first launch does: {@code createDefaultConfig}, then {@code writeConfig}. */
    static Path firstLoad(final Path dir) {
        final SynchronizedConfig defaults = new SynchronizedConfig(InMemoryCommentedFormat.defaultInstance(), java.util.LinkedHashMap::new);
        defaults.bulkCommentedUpdate((final CommentedConfig c) -> ClientConfig.SPEC.correct(c));
        final Path file = dir.resolve(ClientConfig.FILE);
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

    /** The spec accepts the loaded config, as {@code ModConfig.setConfig} does (FML's LoadedConfig is package-private). */
    static void accept(final CommentedConfig c) throws Exception {
        final Class<?> loaded = Class.forName("net.neoforged.fml.config.LoadedConfig");
        final java.lang.reflect.Constructor<?> make = loaded.getDeclaredConstructor(CommentedConfig.class, Path.class, net.neoforged.fml.config.ModConfig.class);
        make.setAccessible(true);
        ClientConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(c, null, null));
    }

    @Test
    void theFirstLaunchWritesAFileThatReadsBackCorrect(@TempDir final Path dir) throws Exception {
        final Path file = firstLoad(dir);
        final CommentedConfig c = read(file);
        assertTrue(ClientConfig.SPEC.isCorrect(c), Files.readString(file));
        assertEquals("shared", c.get("cue_draw"));
        assertEquals(1.0, ((Number) c.get("cue_opacity")).doubleValue());
        assertEquals(Integer.valueOf(-12), c.get("hud_offset"));
        assertEquals(Boolean.FALSE, c.get("hide_hud"));
    }

    @Test
    void anEmptyFileIsCorrected(@TempDir final Path dir) throws Exception {
        final Path file = dir.resolve(ClientConfig.FILE);
        Files.writeString(file, "");
        assertEquals("shared", load(file).get("cue_draw"));
        assertTrue(ClientConfig.SPEC.isCorrect(read(file)));
    }

    @Test
    void aFileFrom071WithoutTheKeyGainsItAndKeepsItsValues(@TempDir final Path dir) throws Exception {
        // the author's instance holds such a file: 0.7.0 or 0.7.1 wrote every key but cue_draw
        final Path file = dir.resolve(ClientConfig.FILE);
        Files.writeString(file, "cue_opacity = 0.5\nhud_offset = 12\nhud_scale = 1.0\nhide_hud = false\n");
        final CommentedConfig c = load(file);
        assertEquals("shared", c.get("cue_draw"));
        assertEquals(Integer.valueOf(12), c.get("hud_offset"), "a value that is right is kept, the old default included");
        assertEquals(0.5, ((Number) c.get("cue_opacity")).doubleValue());
    }

    @Test
    void theAuthorsFileWithPhotonOffGetsBothSwitchesOnUnderTheirNewNames(@TempDir final Path dir) throws Exception {
        // 0.13.0, the author's answer 100: his file holds photon_tint = false and photon_beam = false under [effects]; a changed
        // default would not change them, so the keys are renamed: the old lines go, the new ones come at their default, true
        final Path file = dir.resolve(ClientConfig.FILE);
        Files.writeString(file, "cue_draw = \"shared\"\n\n[effects]\n\tphoton_tint = false\n\tphoton_beam = false\n");
        final CommentedConfig c = load(file);
        assertEquals(Boolean.TRUE, c.get("effects.photon_colour"));
        assertEquals(Boolean.TRUE, c.get("effects.photon_beams"));
        org.junit.jupiter.api.Assertions.assertNull(c.get("effects.photon_tint"), "the old key is dropped");
        org.junit.jupiter.api.Assertions.assertNull(c.get("effects.photon_beam"));
        final String written = Files.readString(file);
        assertTrue(!written.contains("photon_tint") && written.contains("photon_colour = true"), written);
        // the control: a file that turns the new keys off keeps them off
        Files.writeString(file, "[effects]\n\tphoton_colour = false\n\tphoton_beams = false\n");
        assertEquals(Boolean.FALSE, load(file).get("effects.photon_colour"));
    }

    @Test
    void theCarvingSettingsAreWrittenAtFirstLaunch(@TempDir final Path dir) throws Exception {
        final CommentedConfig c = read(firstLoad(dir));
        assertEquals("buffer", c.get("carving.body_draw"));
        assertEquals("xray", c.get("carving.guide_mode"));
        assertEquals("target", c.get("carving.xray_layer"));
        assertEquals(0.25, ((Number) c.get("carving.xray_alpha")).doubleValue(), "0.16.1: a quarter strength (B-192)");
        assertEquals(true, c.get("carving.guide_wireframe"), "0.16.1: the wireframe on");
        assertEquals("near", c.get("carving.guide_wireframe_edges"), "0.17.0: near, his choice (B-196)");
        assertEquals("cube", c.get("carving.chip_outline"));
        final Path file = dir.resolve(ClientConfig.FILE);
        Files.writeString(file, "[carving]\n\tchip_outline = \"red\"\n\txray_alpha = 0.01\n");
        final CommentedConfig fixed = load(file);
        assertEquals("cube", fixed.get("carving.chip_outline"), "an unknown word is corrected to the default");
        assertEquals(0.1, ((Number) fixed.get("carving.xray_alpha")).doubleValue(), 1e-9, "below the 0.1 floor: NeoForge clamps it to the floor");
    }

    @Test
    void aWrongWordIsCorrectedToShared(@TempDir final Path dir) throws Exception {
        final Path file = dir.resolve(ClientConfig.FILE);
        for (final String word : new String[] {"OWN", "fabulous", ""}) {
            Files.writeString(file, "cue_draw = \"" + word + "\"\n");
            assertEquals("shared", load(file).get("cue_draw"), word);
        }
        Files.writeString(file, "cue_draw = 3\n");
        assertEquals("shared", load(file).get("cue_draw"), "a number");
    }

    @Test
    void refreshReadsTheLoadedPath(@TempDir final Path dir) throws Exception {
        final Path file = dir.resolve(ClientConfig.FILE);
        Files.writeString(file, "cue_draw = \"own\"\ncue_opacity = 0.25\nhud_offset = 5\nhud_scale = 2.0\nhide_hud = true\n");
        accept(load(file));
        ClientConfig.refresh();
        assertEquals(CueService.DrawPath.OWN, ClientConfig.cueDraw());
        assertEquals(0.25F, ClientConfig.cueOpacity());
        assertEquals(5, ClientConfig.hudOffset());
        assertTrue(ClientConfig.hudHidden());
        // back to the defaults for the other tests
        accept(read(firstLoad(dir)));
        ClientConfig.refresh();
        assertEquals(CueService.DrawPath.SHARED, ClientConfig.cueDraw());
        assertEquals(-12, ClientConfig.hudOffset());
    }
}
