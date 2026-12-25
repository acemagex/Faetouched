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

/** No player reads a raw key: every text the code and the sounds ask for stands in the language file, and so does the name of each item and of the log. */
class LangTest {

    private static final Path ASSETS = Path.of(System.getProperty("pollard.assets"));
    private static final Pattern KEY = Pattern.compile("\"((?:subtitles[.])?pollard[.][a-z_.]+)\"");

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

        final Matcher subtitles = KEY.matcher(Files.readString(ASSETS.resolve("sounds.json")));
        while (subtitles.find()) asked.add(subtitles.group(1));
        try (Stream<Path> items = Files.list(ASSETS.resolve("models/item"))) {
            items.forEach(f -> asked.add("item.pollard." + f.getFileName().toString().replace(".json", "")));
        }

        asked.add("entity.pollard.felled_log");
        // the game's own screen for a mod's settings asks for these
        for (final String of : new String[] {"title", "section.pollard.client.toml", "section.pollard.client.toml.title"}) asked.add("pollard.configuration." + of);
        // Qualia names a quale, and each of its levels, by its ID
        final Path quale = Path.of(System.getProperty("pollard.data"), "qualia/quale/soundness.json");
        asked.add("quale.pollard.soundness");
        JsonParser.parseString(Files.readString(quale)).getAsJsonObject().getAsJsonObject("shape").getAsJsonArray("steps").forEach(step -> asked.add("quale.pollard.soundness." + step.getAsString()));

        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        assertEquals(asked, new TreeSet<>(words.keySet()));
    }
}
