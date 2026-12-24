package dev.acemagex.trellis.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.Recorded;
import dev.acemagex.trellis.TestData;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What the load says of files good and bad, for the plant editor ({@link Recorded}), and the files that editor saved. */
class PreviewReadersTest {

    @Test
    void theRecordedFilesAreReadAsTheyWere() {
        Recorded.hold("readers", c -> {
            final TrellisReaders.Loaded l = Recorded.read(c);
            final JsonObject out = new JsonObject();
            out.add("refused", list(l.refused()));
            out.add("warnings", list(l.warnings()));
            return out;
        });
    }

    private static JsonArray list(final List<String> lines) {
        final JsonArray out = new JsonArray();
        lines.forEach(out::add);
        return out;
    }

    /**
     * {@code editor.json} is what the plant editor saves when a plant is made in it, a crossbreed and its parents' pair with
     * it: the files' own text, held against the editor by {@code tools/test-editors.js}. The mod must load them whole.
     */
    @Test
    void thePlantsMadeInTheEditorLoad() {
        final JsonObject made = JsonParser.parseString(Recorded.text(Recorded.folder().resolve("editor.json"))).getAsJsonObject();
        final TrellisReaders.Files f = TestData.files();
        int plants = 0;
        for (final Map.Entry<String, JsonElement> e : made.getAsJsonObject("files").entrySet()) {
            final String[] at = e.getKey().split("/", 2);
            final JsonElement read = JsonParser.parseString(e.getValue().getAsString());
            if (at[0].equals("species")) plants++;
            (at[0].equals("species") ? f.species() : f.pairs()).put(TestData.id(at[1]), read);
        }
        assertTrue(plants > 0, "no plant was made");
        final TrellisReaders.Loaded l = TrellisReaders.read(f, i -> made.getAsJsonArray("items").contains(new com.google.gson.JsonPrimitive(i)));
        assertEquals(List.of(), l.refused());
        assertEquals(List.of(), l.warnings());
        final JsonObject expect = new JsonObject();
        for (final String key : made.getAsJsonObject("read").keySet()) {
            final var s = l.data().species(key).orElseThrow(() -> new AssertionError(key + " did not load"));
            expect.addProperty(key, "tier " + s.tier() + ", difficulty " + s.difficulty() + ", plot " + s.plot() + ", water " + Recorded.number(s.water())
                    + ", growth " + Recorded.number(s.growth()) + ", hardiness " + Recorded.number(s.hardiness()) + ", fertility " + Recorded.number(s.fertility())
                    + ", mana " + s.mana() + ", wilt " + Recorded.number(s.wilt()) + ", model " + s.model() + ", produce " + s.produce() + ", bred from "
                    + l.data().pairs().all().stream().filter(p -> p.child().equals(key)).map(p -> p.a() + " x " + p.b()).toList());
        }
        assertEquals(made.getAsJsonObject("read"), expect, "what the mod read is what was typed");
    }
}
