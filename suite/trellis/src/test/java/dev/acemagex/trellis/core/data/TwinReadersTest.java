package dev.acemagex.trellis.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.Twin;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * What the reader says of a file that is wrong, shared with the plant editor (visualizer/src/shared/garden/defs.ts),
 * which shows the same words at the field. {@code testing/twin-cases/readers.json}: each case changes the starting data.
 */
class TwinReadersTest {

    @Test
    void everyChangeIsAnsweredAsRecorded() {
        final JsonObject answers = new JsonObject();
        for (final JsonElement e : Twin.read("readers").getAsJsonArray("cases")) {
            final JsonObject c = e.getAsJsonObject();
            final TrellisReaders.Files f = TestData.files();
            change(c, f);
            final Set<String> items = new HashSet<>();
            if (c.has("items")) c.getAsJsonArray("items").forEach(i -> items.add(i.getAsString()));
            final TrellisReaders.Loaded l = c.has("items") ? TrellisReaders.read(f, items::contains) : TrellisReaders.read(f);
            final JsonObject o = new JsonObject();
            o.add("refused", list(l.refused()));
            o.add("warnings", list(l.warnings()));
            o.addProperty("species", l.data().species().size());
            o.addProperty("pairs", l.data().pairs().all().size());
            o.addProperty("tiers", l.data().tiers().size());
            final String name = c.get("name").getAsString();
            assertEquals(false, answers.has(name), "two cases are called " + name);
            answers.add(name, o);
        }
        Twin.check("readers", answers);
    }

    /** {@code merge}: fields put into a file, null taking one out; {@code replace}: a file as a whole, null for none. */
    private static void change(final JsonObject c, final TrellisReaders.Files f) {
        for (final String how : List.of("merge", "replace")) {
            if (!c.has(how)) continue;
            for (final Map.Entry<String, JsonElement> kind : c.getAsJsonObject(how).entrySet()) {
                final Map<String, JsonElement> files = of(f, kind.getKey());
                for (final Map.Entry<String, JsonElement> file : kind.getValue().getAsJsonObject().entrySet()) {
                    if (how.equals("merge")) {
                        final JsonObject o = files.get(file.getKey()).getAsJsonObject();
                        for (final Map.Entry<String, JsonElement> field : file.getValue().getAsJsonObject().entrySet()) {
                            if (field.getValue().isJsonNull()) o.remove(field.getKey());
                            else o.add(field.getKey(), field.getValue());
                        }
                    } else if (file.getValue().isJsonNull()) {
                        files.remove(file.getKey());
                    } else {
                        files.put(file.getKey(), file.getValue());
                    }
                }
            }
        }
    }

    private static Map<String, JsonElement> of(final TrellisReaders.Files f, final String kind) {
        return switch (kind) {
            case "species" -> f.species();
            case "pairs" -> f.pairs();
            case "pest" -> f.pests();
            case "weed" -> f.weeds();
            case "tier" -> f.tiers();
            case "settings" -> f.settings();
            default -> throw new IllegalArgumentException("no kind " + kind);
        };
    }

    private static JsonArray list(final List<String> of) {
        final JsonArray out = new JsonArray();
        of.forEach(out::add);
        return out;
    }
}
