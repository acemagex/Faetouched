package dev.acemagex.dwindle;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

/** No player reads a raw key, and no line is left that nobody asks for. */
class LangTest {

    private static final Pattern KEY = Pattern.compile("translatable\\(\"(dwindle[.][a-z_.]+)\"");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("dwindle.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) asked.add(m.group(1));
            }
        }
        final Path words = Path.of(System.getProperty("dwindle.assets"), "lang/en_us.json");
        assertEquals(new TreeSet<>(JsonParser.parseString(Files.readString(words)).getAsJsonObject().keySet()), asked);
    }
}
