package dev.acemagex.cantrip;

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

/** No player reads a raw key: every text the code asks for stands in the language file, and every item with a model has a name. */
class LangTest {

    private static final Path ASSETS = Path.of(System.getProperty("cantrip.data")).resolve("../assets/cantrip");
    private static final Path SOURCES = Path.of(System.getProperty("cantrip.data")).resolve("../../java");
    /** A key written out; one that ends in a point or a _ has its last part added where it is used. A system property is none. */
    private static final Pattern KEY = Pattern.compile("(getBoolean[(]|getProperty[(])?\"((?:[a-z]+[.])?cantrip[.][a-z_.0-9]+)\"");

    /** Keys a pack may give words to, asked for before Cantrip writes its own. */
    private static final Set<String> PACKS = Set.of("cantrip.pair.", "cantrip.enchantment_words.");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(SOURCES)) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) if (m.group(1) == null) asked.add(m.group(2));
            }
        }
        assertTrue(asked.containsAll(List.of("cantrip.learned", "cantrip.make.made", "cantrip.refused.")), "the reader finds no keys: " + asked);
        try (Stream<Path> models = Files.list(ASSETS.resolve("models/item"))) {
            models.forEach(m -> asked.add("item.cantrip." + m.getFileName().toString().replace(".json", "")));
        }
        asked.addAll(List.of("emi.category.cantrip.cuts", "emi.category.cantrip.staves", "emi.category.cantrip.glyphs"));       // EMI makes these keys itself
        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        asked.removeIf(key -> PACKS.contains(key) || words.has(key) || (key.endsWith(".") || key.endsWith("_")) && words.keySet().stream().anyMatch(k -> k.startsWith(key)));
        assertEquals(Set.of(), asked);
    }
}
