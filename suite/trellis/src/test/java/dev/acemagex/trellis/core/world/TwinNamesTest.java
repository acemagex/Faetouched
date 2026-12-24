package dev.acemagex.trellis.core.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.trellis.Twin;
import org.junit.jupiter.api.Test;

/** What a kind is called and under which language key, shared with the plant editor (visualizer/src/shared/garden/names.ts). */
class TwinNamesTest {

    @Test
    void everyNameIsAsRecorded() {
        final JsonArray names = new JsonArray();
        for (final JsonElement e : Twin.read("names").getAsJsonArray("ids")) {
            final JsonObject o = new JsonObject();
            o.add("id", e);
            o.addProperty("key", Names.key("species", e.getAsString()));
            o.addProperty("spelled", Names.spelled(e.getAsString()));
            names.add(o);
        }
        final JsonObject out = new JsonObject();
        out.add("names", names);
        Twin.check("names", out);
    }
}
