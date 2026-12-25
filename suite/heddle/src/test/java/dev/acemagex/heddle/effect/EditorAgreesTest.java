package dev.acemagex.heddle.effect;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The visualizer's effect editor says of an effect what Heddle says of it. {@code editor/effects.json} holds a few thousand
 * altered effects with the editor's verdict and costs; {@code node visualizer/src/effect-editor/record.ts} writes it.
 */
class EditorAgreesTest {

    @Test
    void theEditorTakesWhatHeddleTakesAndCountsTheSameCosts() throws IOException {
        final JsonObject recorded;
        try (var in = new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/editor/effects.json")), StandardCharsets.UTF_8)) {
            recorded = JsonParser.parseReader(in).getAsJsonObject();
        }
        final Map<ResourceLocation, JsonElement> layers = new HashMap<>();
        recorded.getAsJsonObject("layers").entrySet().forEach(e -> layers.put(ResourceLocation.parse(e.getKey()), e.getValue()));
        final List<String> wrong = new ArrayList<>();
        int taken = 0;
        final JsonArray cases = recorded.getAsJsonArray("cases");
        for (final JsonElement e : cases) {
            final JsonObject c = e.getAsJsonObject();
            final JsonElement effect = altered(recorded.getAsJsonArray("bases").get(c.get("base").getAsInt()).deepCopy(), c);
            final DataResult<LayeredEffect> read = LayeredEffect.read(effect, layers);
            final JsonElement says = c.get("says");
            if (read.result().isEmpty()) {
                if (!says.isJsonNull()) wrong.add("Heddle refuses it (" + read.error().orElseThrow().message() + "): " + c);
            } else if (says.isJsonNull()) {
                wrong.add("only the editor refuses it: " + c);
            } else {
                taken++;
                if (!same(costs(read.result().get()), says.getAsJsonArray())) wrong.add("Heddle counts " + costs(read.result().get()) + ": " + c);
            }
        }
        assertTrue(cases.size() > 1000 && taken > 200, cases.size() + " cases, " + taken + " taken");
        assertTrue(wrong.isEmpty(), () -> wrong.size() + " differ:\n" + String.join("\n", wrong.subList(0, Math.min(40, wrong.size()))));
    }

    private static List<LayeredEffect.Cost> costs(final LayeredEffect e) {
        final List<LayeredEffect.Cost> out = new ArrayList<>();
        e.moments().forEach((m, layers) -> out.add(LayeredEffect.Cost.of(layers, m.held() ? 200 : 0)));
        if (!e.plain().isEmpty()) out.add(LayeredEffect.Cost.of(e.plain(), 0));
        return out;
    }

    private static boolean same(final List<LayeredEffect.Cost> ours, final JsonArray theirs) {
        if (ours.size() != theirs.size()) return false;
        for (int i = 0; i < ours.size(); i++) {
            final LayeredEffect.Cost a = ours.get(i);
            final JsonArray b = theirs.get(i).getAsJsonArray();
            if (a.layers() != b.get(0).getAsInt() || a.sprites() != b.get(1).getAsInt() || a.photon() != b.get(3).getAsInt()) return false;
            // the game counts in floats, the page in doubles
            if (Math.abs(a.cover() - b.get(2).getAsDouble()) > 0.002 + a.cover() * 1e-4) return false;
        }
        return true;
    }

    /** The effect with one place put to another value, or taken out. */
    private static JsonElement altered(final JsonElement effect, final JsonObject c) {
        final JsonArray path = c.getAsJsonArray("path");
        if (path.isEmpty()) return effect;
        JsonElement at = effect;
        for (int i = 0; i < path.size() - 1; i++) at = at instanceof JsonArray a ? a.get(path.get(i).getAsInt()) : at.getAsJsonObject().get(path.get(i).getAsString());
        final JsonElement last = path.get(path.size() - 1);
        final JsonElement value = c.get("value");
        if (at instanceof JsonArray a) {
            if (value == null) a.remove(last.getAsInt());
            else a.set(last.getAsInt(), value);
        } else if (value == null) {
            at.getAsJsonObject().remove(last.getAsString());
        } else {
            at.getAsJsonObject().add(last.getAsString(), value);
        }
        return effect;
    }
}
