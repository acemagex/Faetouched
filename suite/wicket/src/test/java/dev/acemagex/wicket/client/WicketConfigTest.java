package dev.acemagex.wicket.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.electronwill.nightconfig.toml.TomlWriter;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.wicket.door.Word;
import dev.acemagex.wicket.start.Castle;
import dev.acemagex.wicket.start.Progress;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The first start with no {@code config/wicket-client.toml} yet, and the words for what the castle can be. */
class WicketConfigTest {

    @AfterEach
    void unload() {
        WicketConfig.SPEC.acceptConfig(null);
    }

    @Test
    void aFirstStartWritesAFileThatReadsBackCorrectWithTheCastleOff() throws Exception {
        assertFalse(WicketConfig.on(), "before the file is read");
        assertTrue(WicketConfig.night(), "before the file is read");
        assertFalse(Apart.isOn(), "before the file is read");
        // as FML's ConfigTracker does it: an empty config is corrected, which asks every setting's check about null
        final CommentedConfig made = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        WicketConfig.SPEC.correct(made);
        final String text = new TomlWriter().writeToString(made);
        final CommentedConfig read = TomlFormat.instance().createParser().parse(text);
        assertTrue(WicketConfig.SPEC.isCorrect(read), "a default that its own check refuses:\n" + text);
        accept(read);
        assertFalse(WicketConfig.on(), "shipped off");
        assertEquals("", WicketConfig.WHICH.get());
        assertEquals(List.of("unium.leadOnServer=false", "wicket.castle.name="), WicketConfig.properties(), "an empty name is said too: the player's own properties could hold another");
        assertEquals(WicketConfig.Flight.LONG, WicketConfig.FLIGHT.get());
        assertEquals(WicketConfig.Keep.AUTOMATIC, WicketConfig.KEEP.get());
        assertTrue(WicketConfig.night());
        WicketConfig.NIGHT.set(false);
        assertFalse(WicketConfig.night(), "the player's choice counts at once");
        assertTrue(WicketConfig.READ_APART.get(), "a chosen world is read beside the game");
        assertEquals(2560, WicketConfig.HEAP_MB.get());
        assertEquals(List.of("unium.leadOnServer=false"), WicketConfig.JAVA.get());
        assertTrue(WicketConfig.NEVER.get().contains("kubejs/config/web_server.json"));
    }

    @Test
    void theCastlesServerHearsWhichOne() throws Exception {
        final CommentedConfig c = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
        WicketConfig.SPEC.correct(c);
        c.set("which", "crescent");
        assertTrue(WicketConfig.SPEC.isCorrect(c));
        accept(c);
        assertEquals(List.of("unium.leadOnServer=false", "wicket.castle.name=crescent"), WicketConfig.properties(), "after the player's, so that Java takes ours");
        // somebody changes it while the game runs: the picture was of the old one, so the castle stays the old one too
        c.set("which", "another");
        load(c);
        assertEquals("crescent", WicketConfig.WHICH.get());
        accept(c);
        assertEquals("another", WicketConfig.WHICH.get(), "from the next start on");
        for (final String s : List.of("../castle", "Crescent", "a.zip")) {
            c.set("which", s);
            assertFalse(WicketConfig.SPEC.isCorrect(c), s);
        }
    }

    @Test
    void everyScreenAndReasonHasWords() throws Exception {
        final String text;
        try (InputStream in = WicketConfigTest.class.getResourceAsStream("/assets/wicket/lang/en_us.json")) {
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        final JsonObject words = JsonParser.parseString(text).getAsJsonObject();
        // the reader takes the last of two and says nothing, and two branches joined without a conflict once left four
        assertEquals(words.size(), text.lines().filter(l -> l.startsWith("  \"")).count(), "a word that stands twice");
        for (final String s : List.of("wicket.button.to", "wicket.button.again", "wicket.button.again.tip", "wicket.waking.title", "wicket.waking.gate", "wicket.waking.escape", "wicket.menu.title", "wicket.menu.worlds", "wicket.works.name", "wicket.works.not_made", "wicket.works.not_opened", "wicket.works.kept", "wicket.lake.mist", "wicket.clouds.mist", "wicket.works.not_here", "wicket.works.saved", "wicket.works.not_saved", "wicket.doorway.unread", "wicket.doorway.unread.why")) assertTrue(words.has(s), s);
        for (final Progress.Step s : Progress.Step.values()) assertTrue(words.has("wicket.waking." + s.name().toLowerCase(Locale.ROOT)), s.name());
        for (final Word w : Word.values()) assertTrue(words.has(w.key()), w.name());
        for (final Castle.Why w : Castle.Why.values()) assertTrue(words.has("wicket.why." + w.name().toLowerCase(Locale.ROOT)), w.name());
        for (final var e : WicketConfig.SPEC.getSpec().valueMap().keySet()) assertTrue(words.has("wicket.configuration." + e), e);
    }

    /** FML's own record of a loaded file is package-private. */
    private static void load(final CommentedConfig read) throws Exception {
        final var make = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
        make.setAccessible(true);
        WicketConfig.SPEC.acceptConfig((IConfigSpec.ILoadedConfig) make.newInstance(read, null, null));
    }

    /** As at the start of a game: what counts only from then on is read anew. */
    private static void accept(final CommentedConfig read) throws Exception {
        load(read);
        WicketConfig.SPEC.resetCaches(ModConfigSpec.RestartType.GAME);
    }
}
