package dev.acemagex.anneal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** No player reads a raw key: every text the code or a shipped file asks for stands in the language file. */
class LangTest {

    private static final Path DATA = Path.of(System.getProperty("anneal.data"), "anneal");
    private static final Pattern KEY = Pattern.compile("\"((?:[a-z]+[.])?anneal[.][a-z_.]+)\"");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("anneal.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) asked.add(m.group(1));
            }
        }
        assertFalse(asked.isEmpty());
        // Qualia names a quale by its ID
        try (Stream<Path> qualia = Files.list(DATA.resolve("qualia/quale"))) {
            qualia.map(f -> f.getFileName().toString().replace(".json", "")).forEach(id -> asked.add("quale.anneal." + id));
        }
        Shipped.definitions().metals().values().forEach(metal -> metal.bands().forEach(band -> asked.add("anneal.band." + band.name())));

        final JsonObject words = JsonParser.parseString(Files.readString(DATA.resolve("../../assets/anneal/lang/en_us.json"))).getAsJsonObject();
        asked.removeIf(key -> words.has(key) || key.endsWith(".") && words.keySet().stream().anyMatch(k -> k.startsWith(key)));
        assertEquals(Set.of(), asked);
    }
}
