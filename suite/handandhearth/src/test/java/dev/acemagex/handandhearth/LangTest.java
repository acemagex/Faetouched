package dev.acemagex.handandhearth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.handandhearth.rules.About;
import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Reading;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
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
    private static final Set<String> FITS = Arrays.stream(Fit.values()).map(f -> f.name().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
    /** The keys the code puts together: how each begins, and every way it can end. */
    private static final Map<String, Set<String>> ENDS = Map.of("handandhearth.telling.stands.", FITS, "handandhearth.telling.next.", FITS, "handandhearth.telling.when.", words(),
            "handandhearth.page.time.", Set.of("days", "sun_hours", "hours", "minutes", "seconds"),
            // these fall back on the name in the file, or the block's own
            "handandhearth.stage.", Set.of(), "handandhearth.handle.", Set.of(), "handandhearth.measure.", Set.of());

    /** Every word there is for a time, found by asking for many. */
    private static Set<String> words() {
        final Set<String> out = new TreeSet<>();
        for (long ticks = 0; ticks < 3 * Reading.DAY; ticks += 50) {
            out.add(About.in(ticks).word());
            for (long now = 0; now < Reading.DAY; now += 500) out.add(About.by(now, ticks).word());
        }
        out.add(About.in(100 * Reading.DAY).word());
        return out;
    }

    /** Whether a key has a name of its own to fall back on, so that it needs no words: a row names one whole. */
    private static boolean fallsBack(final String key) {
        return ENDS.entrySet().stream().anyMatch(e -> e.getValue().isEmpty() && key.startsWith(e.getKey()));
    }

    @Test
    void everyTextHasItsWords() throws IOException {
        final Set<String> asked = new TreeSet<>();
        try (Stream<Path> sources = Files.walk(Path.of(System.getProperty("handandhearth.sources")))) {
            for (final Path f : sources.filter(p -> p.toString().endsWith(".java")).toList()) {
                final Matcher m = KEY.matcher(Files.readString(f));
                while (m.find()) {
                    final String key = m.group(1);
                    if (!key.endsWith(".")) {
                        if (!fallsBack(key)) asked.add(key);
                        continue;
                    }
                    assertTrue(ENDS.containsKey(key), "nobody says how a key that begins with " + key + " may end");
                    ENDS.get(key).forEach(end -> asked.add(key + end));
                }
            }
        }
        assertFalse(asked.isEmpty());
        final JsonObject words = JsonParser.parseString(Files.readString(Path.of(System.getProperty("handandhearth.data"), "../assets/handandhearth/lang/en_us.json"))).getAsJsonObject();
        // a block's own name is asked for by the game, and what a line of Jade's is about by Jade
        assertEquals(asked, words.keySet().stream().filter(k -> !k.startsWith("block.") && !k.startsWith("config.jade.")).collect(Collectors.toCollection(TreeSet::new)));
    }
}
