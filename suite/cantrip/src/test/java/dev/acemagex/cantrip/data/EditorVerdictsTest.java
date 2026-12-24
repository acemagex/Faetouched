package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.cantrip.TestEnv;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.SortedMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * The visualizer's magic editor tells the author what Cantrip will refuse before a file is saved. {@code editor/verdicts.json}
 * holds what it said of the slice with one thing changed each time; the loader must say the same of each. A rule changed
 * here alone fails this test, and one changed in the editor alone fails the editor's own, which writes that file again
 * ({@code node visualizer/src/magic-editor/record.ts}).
 */
class EditorVerdictsTest {

    static JsonElement resource(final String name) {
        try (InputStream in = Objects.requireNonNull(EditorVerdictsTest.class.getResourceAsStream("/editor/" + name), name)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (final IOException e) {
            throw new AssertionError(e);
        }
    }

    /** The value with {@code to} at a JSON pointer, or with nothing there. */
    static JsonElement changed(final JsonElement from, final String pointer, final JsonElement to) {
        if (pointer.isEmpty()) return to;
        final JsonElement out = from.deepCopy();
        final String[] steps = pointer.substring(1).split("/", -1);
        JsonElement at = out;
        for (int i = 0; i < steps.length; i++) {
            final String step = steps[i].replace("~1", "/").replace("~0", "~");
            final boolean last = i == steps.length - 1;
            if (at.isJsonArray()) {
                final JsonArray a = at.getAsJsonArray();
                final int n = Integer.parseInt(step);
                if (!last) at = a.get(n);
                else if (to == null) a.remove(n);
                else a.set(n, to);
            } else {
                final JsonObject o = at.getAsJsonObject();
                if (!last) at = o.get(step);
                else if (to == null) o.remove(step);
                else o.add(step, to);
            }
        }
        return out;
    }

    @Test
    void theLoaderSaysWhatTheEditorSaid() {
        final List<String> apart = new ArrayList<>();
        int refused = 0;
        int read = 0;
        for (final JsonElement e : resource("verdicts.json").getAsJsonArray()) {
            final JsonArray c = e.getAsJsonArray();
            final String[] file = c.get(0).getAsString().split(" ");
            final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files = TestEnv.sliceFiles();
            final ResourceLocation id = ResourceLocation.parse(file[1]);
            files.get(file[0]).put(id, changed(files.get(file[0]).get(id), c.get(1).getAsString(), c.get(2).isJsonNull() ? null : c.get(2).getAsJsonObject().get("is")));
            final DataReader.Result r = DataReader.read(files, TestEnv.env());
            final boolean own = r.log().stream().anyMatch(l -> l.startsWith("refused " + file[0] + " " + file[1] + ": "));
            final String loader = (own ? "refused" : "read") + ", with " + (r.log().size() - (own ? 1 : 0)) + " others refused and " + r.reports().size() + " reports";
            final String editor = (c.get(3).getAsBoolean() ? "refused" : "read") + ", with " + c.get(4).getAsInt() + " others refused and " + c.get(5).getAsInt() + " reports";
            if (!loader.equals(editor)) apart.add(c.get(0).getAsString() + " " + c.get(1).getAsString() + " " + c.get(2) + "\n    the editor: " + editor + "\n    the loader: " + loader + " " + r.log() + " " + r.reports());
            if (own) refused++; else read++;
        }
        assertEquals("", String.join("\n", apart.subList(0, Math.min(apart.size(), 400))), apart.size() + " of the editor's verdicts are not the loader's");
        assertTrue(refused > 100 && read > 100, "both kinds of answer are tried: " + refused + " refused, " + read + " read");
    }
}
