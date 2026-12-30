package dev.acemagex.dwindle;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

/** No player reads a raw key, and no line is left that nobody asks for. */
class LangTest {

    private static final Pattern KEY = Pattern.compile("translatable\\(\"(dwindle[.][a-z_.]+)\"");
    /** A key of the keyboard and its heading, and an item and a block by the names they are registered under. */
    private static final Pattern KEYBOARD = Pattern.compile("\"(key[.](?:categories[.])?dwindle[a-z_.]*)\"");
    private static final Pattern ITEM = Pattern.compile("registerItem\\(\"([a-z_]+)\"");
    private static final Pattern BLOCK = Pattern.compile("BLOCKS[.]register\\(\"([a-z_]+)\"");

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("dwindle.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final String code = Files.readString(f);
                for (final Pattern p : List.of(KEY, KEYBOARD)) for (final Matcher m = p.matcher(code); m.find(); ) asked.add(m.group(1));
                for (final Matcher m = ITEM.matcher(code); m.find(); ) asked.add("item.dwindle." + m.group(1));
                for (final Matcher m = BLOCK.matcher(code); m.find(); ) asked.add("block.dwindle." + m.group(1));
            }
        }
        final Path words = Path.of(System.getProperty("dwindle.assets"), "lang/en_us.json");
        assertEquals(new TreeSet<>(JsonParser.parseString(Files.readString(words)).getAsJsonObject().keySet()), asked);
    }
}
