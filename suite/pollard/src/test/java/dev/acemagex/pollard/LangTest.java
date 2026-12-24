package dev.acemagex.pollard;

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

/** No player reads a raw key: every text the code asks for stands in the language file. */
class LangTest {

    private static final Pattern KEY = Pattern.compile("\"(pollard[.][a-z_.]+)\"");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("pollard.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) asked.add(m.group(1));
            }
        }
        assertFalse(asked.isEmpty());
        // the keys the code puts together: a compass point and a way
        assertEquals(Set.of("pollard.point.", "pollard.way."), Set.copyOf(asked.stream().filter(k -> k.endsWith(".")).toList()));
        asked.removeIf(k -> k.endsWith("."));
        for (int point = 0; point < 8; point++) asked.add("pollard.point." + point);
        for (final String way : new String[] {"north", "east", "south", "west"}) asked.add("pollard.way." + way);

        final JsonObject words = JsonParser.parseString(Files.readString(Path.of(System.getProperty("pollard.lang")))).getAsJsonObject();
        assertEquals(asked, new TreeSet<>(words.keySet()));
    }
}
