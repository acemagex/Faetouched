package dev.acemagex.nock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.nock.stick.Word;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** No player reads a raw key: every text the code or a shipped file asks for stands in the language file. */
class LangTest {

    private static final Path DATA = Path.of(System.getProperty("nock.data"), "nock");
    private static final Path ASSETS = DATA.resolve("../../assets/nock");
    private static final Pattern KEY = Pattern.compile("\"((?:[a-z]+[.])?nock[.][a-z_.]+)\"");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("nock.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) asked.add(m.group(1));
            }
        }
        assertFalse(asked.isEmpty());
        try (Stream<Path> files = Files.walk(DATA.resolve("stint"))) {
            for (final Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) asked.add(m.group(1));
            }
        }
        assertTrue(asked.contains("nock.stave.spoiled"), "the words of a file are read: " + asked);
        final Matcher subtitles = KEY.matcher(Files.readString(ASSETS.resolve("sounds.json")));
        while (subtitles.find()) asked.add(subtitles.group(1));
        for (final Word w : Word.values()) asked.add(w.key());
        // the game names a block, an item and a tag by its ID; a block's item goes by the block's name, and the picture of a drawn, a tillered or an unstrung bow is no item
        final List<String> blocks = ids(ASSETS.resolve("blockstates"));
        blocks.forEach(id -> asked.add("block.nock." + id));
        ids(ASSETS.resolve("models/item")).stream().filter(id -> !blocks.contains(id) && !id.matches(".*_(pulling_[0-2]|tillered|unstrung)")).forEach(id -> asked.add("item.nock." + id));
        ids(DATA.resolve("tags/item")).forEach(id -> asked.add("tag.item.nock." + id));

        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        asked.removeIf(key -> words.has(key) || key.endsWith(".") && words.keySet().stream().anyMatch(k -> k.startsWith(key)));
        assertEquals(Set.of(), asked);
    }

    /** "Scraped 1 times": a count stands after its word, where one reads as well as many ("%s less" is a share, no count). */
    @Test
    void noWordFollowsACount() throws IOException {
        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        assertEquals(List.of(), words.entrySet().stream().filter(e -> e.getValue().getAsString().matches(".*%s [a-z]+[^s]s\\b.*")).map(Map.Entry::getKey).toList());
    }

    private static List<String> ids(final Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString().replace(".json", "")).toList();
        }
    }
}
