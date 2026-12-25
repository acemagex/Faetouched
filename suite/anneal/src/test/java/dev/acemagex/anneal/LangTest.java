package dev.acemagex.anneal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonElement;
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
        temperSteps().forEach(step -> asked.add("quale.anneal.temper." + step));

        final JsonObject words = JsonParser.parseString(Files.readString(ASSETS.resolve("lang/en_us.json"))).getAsJsonObject();
        asked.removeIf(key -> words.has(key) || key.endsWith(".") && words.keySet().stream().anyMatch(k -> k.startsWith(key)));
        assertEquals(Set.of(), asked);
    }

    /** Qualia neither stores nor shows a quale's lowest step, so a temper colour there would be a blade that says nothing of its temper. */
    @Test
    void everyTemperColourIsAStepAboveTheLowest() throws IOException {
        final List<String> steps = temperSteps();
        Shipped.definitions().metals().forEach((id, metal) -> assertEquals(steps.subList(1, steps.size()), metal.temper().colours().stream().map(colour -> colour.name()).toList(), id.toString()));
    }

    /** Anneal counts its temper colours from 0 (straw), and step 0 of the quale is "untempered". A server row sees this only with Qualia, and the planted faults run without it. */
    @Test
    void aFinishedPieceCarriesTheStepOfItsColour() throws IOException {
        final List<String> steps = temperSteps();
        for (final String work : ids(DATA.resolve("anneal/work"))) {
            final JsonObject file = JsonParser.parseString(Files.readString(DATA.resolve("anneal/work/" + work + ".json"))).getAsJsonObject();
            if (!file.has("quench")) continue;
            final List<JsonObject> given = file.getAsJsonObject("finish").getAsJsonArray("outcomes").asList().stream().map(JsonElement::getAsJsonObject)
                    .filter(outcome -> outcome.get("quale").getAsString().equals("anneal:temper")).toList();
            assertEquals(1, given.size(), work + ": one outcome gives the temper");
            Shipped.definitions().metals().forEach((id, metal) -> {
                for (int i = 0; i < metal.temper().colours().size(); i++) {
                    assertEquals(metal.temper().colours().get(i).name(), steps.get(number(given.getFirst().get("number"), i)), work + " of " + id);
                }
            });
        }
    }

    /** What a number in a file comes to for a piece at this temper colour; it knows the few kinds the shipped files use. */
    private static int number(final JsonElement json, final int colour) {
        if (json.isJsonPrimitive()) return json.getAsInt();
        final JsonObject o = json.getAsJsonObject();
        return switch (o.get("type").getAsString()) {
            case "anneal:temper" -> colour;
            case "sum" -> o.getAsJsonArray("terms").asList().stream().mapToInt(term -> number(term, colour)).sum();
            default -> throw new AssertionError("this test does not know the number " + json);
        };
    }

    private static List<String> temperSteps() throws IOException {
        return JsonParser.parseString(Files.readString(DATA.resolve("qualia/quale/temper.json"))).getAsJsonObject().getAsJsonObject("shape").getAsJsonArray("steps")
                .asList().stream().map(JsonElement::getAsString).toList();
    }

    private static List<String> ids(final Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(f -> f.getFileName().toString().replace(".json", "")).toList();
        }
    }
}
