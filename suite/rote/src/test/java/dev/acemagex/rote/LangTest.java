package dev.acemagex.rote;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** No player reads a raw key: every text the code asks for stands in the language file, and none stands there for nothing. */
class LangTest {

    private static final Path ASSETS = Path.of(System.getProperty("rote.assets"));

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("rote.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final String text = Files.readString(f);
                final Matcher whole = Pattern.compile("\"(rote[.][a-z_]+[.][a-z_]+)\"").matcher(text);
                while (whole.find()) asked.add(whole.group(1));
                final Matcher said = Pattern.compile("[^.]says\\(\"([a-z_]+)\"\\)").matcher(text);
                while (said.find()) asked.add("rote.golem." + said.group(1));
            }
        }
        assertTrue(asked.contains("rote.golem.cold"), "what a golem says is read: " + asked);
        for (final String id : ids("models/item")) if (!id.equals("hearth")) asked.add("item.rote." + id);
        for (final String id : ids("blockstates")) asked.add("block.rote." + id);
        asked.add("entity.rote.golem");
        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        assertEquals(asked, new TreeSet<>(words.keySet()));
    }

    private static List<String> ids(final String folder) throws IOException {
        try (Stream<Path> files = Files.list(ASSETS.resolve(folder))) {
            return files.map(f -> f.getFileName().toString().replace(".json", "")).toList();
        }
    }
}
