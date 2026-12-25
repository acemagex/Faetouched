package dev.acemagex.handandhearth;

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
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** No player reads a raw key: every text the code asks for stands in the language file, and no other. */
class LangTest {

    private static final Pattern KEY = Pattern.compile("\"((?:[a-z]+[.])?handandhearth[.][a-z_.]+)\"");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("handandhearth.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) asked.add(m.group(1));
            }
        }
        assertFalse(asked.isEmpty());
        final JsonObject words = JsonParser.parseString(Files.readString(Path.of(System.getProperty("handandhearth.data"), "../assets/handandhearth/lang/en_us.json"))).getAsJsonObject();
        // a block's own name is asked for by the game
        assertEquals(asked, words.keySet().stream().filter(k -> !k.startsWith("block.")).collect(Collectors.toCollection(TreeSet::new)));
    }
}
