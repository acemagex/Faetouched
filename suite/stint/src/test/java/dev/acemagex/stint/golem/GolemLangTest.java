package dev.acemagex.stint.golem;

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

/** No player reads a raw key: every text that golems ask for stands in the language file, and none stands there for nothing. */
class GolemLangTest {

    private static final Path ASSETS = Path.of(System.getProperty("stint.sources")).resolveSibling("resources/assets/stint");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("stint.sources"), "dev/acemagex/stint/golem"))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final String text = Files.readString(f);
                final Matcher whole = Pattern.compile("\"(stint[.]golem[.][a-z_.]*[a-z_])\"").matcher(text);
                while (whole.find()) asked.add(whole.group(1));
                final Matcher said = Pattern.compile("[^.]says\\(\"([a-z_]+)\"\\)").matcher(text);
                while (said.find()) asked.add("stint.golem." + said.group(1));
            }
        }
        assertTrue(asked.contains("stint.golem.cold"), "what a golem says is read: " + asked);
        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        assertEquals(asked, new TreeSet<>(words.keySet().stream().filter(k -> k.startsWith("stint.golem.")).toList()));
        for (final String id : List.of("block.stint.golem_hearth", "entity.stint.golem", "item.stint.golem_charm", "item.stint.blank_recording", "item.stint.recording", "item.stint.golem_body")) assertTrue(words.has(id), id);
    }
}
