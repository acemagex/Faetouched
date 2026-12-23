package dev.acemagex.anneal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** No player reads a raw key: every text the code or a shipped file asks for stands in the language file. */
class LangTest {

    private static final Path DATA = Path.of(System.getProperty("anneal.data"), "anneal");
    private static final Path ASSETS = DATA.resolve("../../assets/anneal");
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
        final Matcher subtitles = KEY.matcher(Files.readString(ASSETS.resolve("sounds.json")));
        while (subtitles.find()) asked.add(subtitles.group(1));
        // the game names a block, an item and a tag by its ID, and Qualia a quale; a block's item goes by the block's name
        final List<String> blocks = ids(ASSETS.resolve("blockstates"));
        blocks.forEach(id -> asked.add("block.anneal." + id));
        ids(ASSETS.resolve("models/item")).stream().filter(id -> !blocks.contains(id)).forEach(id -> asked.add("item.anneal." + id));
        ids(DATA.resolve("tags/item")).forEach(id -> asked.add("tag.item.anneal." + id));
        ids(DATA.resolve("qualia/quale")).forEach(id -> asked.add("quale.anneal." + id));
        ids(DATA.resolve("tags/fluid")).forEach(id -> asked.add("tag.fluid.anneal." + id));
        Shipped.definitions().metals().values().forEach(metal -> {
            metal.bands().forEach(band -> asked.add("anneal.band." + band.name()));
            metal.temper().colours().forEach(colour -> asked.add("anneal.temper." + colour.name()));
        });
        for (final JsonElement step : JsonParser.parseString(Files.readString(DATA.resolve("qualia/quale/temper.json"))).getAsJsonObject().getAsJsonObject("shape").getAsJsonArray("steps")) {
            asked.add("quale.anneal.temper." + step.getAsString());
        }

        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        asked.removeIf(key -> words.has(key) || key.endsWith(".") && words.keySet().stream().anyMatch(k -> k.startsWith(key)));
        assertEquals(Set.of(), asked);
    }

    /** Qualia neither stores nor shows a quale's lowest step, so a temper colour there would be a blade that says nothing of its temper. */
    @Test
    void everyTemperColourIsAStepAboveTheLowest() throws IOException {
        final List<String> steps = new ArrayList<>();
        JsonParser.parseString(Files.readString(DATA.resolve("qualia/quale/temper.json"))).getAsJsonObject().getAsJsonObject("shape").getAsJsonArray("steps").forEach(step -> steps.add(step.getAsString()));
        Shipped.definitions().metals().forEach((id, metal) -> assertEquals(steps.subList(1, steps.size()), metal.temper().colours().stream().map(colour -> colour.name()).toList(), id.toString()));
    }

    private static List<String> ids(final Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString().replace(".json", "")).toList();
        }
    }
}
