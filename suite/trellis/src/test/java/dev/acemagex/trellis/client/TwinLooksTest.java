package dev.acemagex.trellis.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.trellis.Twin;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Which files a plant is drawn with, and a stand-in's colours, shared with the plant editor (visualizer/src/shared/garden/looks.ts). */
class TwinLooksTest {

    @Test
    void everyLookIsAsRecorded() {
        final JsonObject asked = Twin.read("looks");
        final JsonArray looks = new JsonArray();
        for (final JsonElement e : asked.getAsJsonArray("looks")) {
            final JsonObject c = e.getAsJsonObject();
            final Set<String> has = new HashSet<>();
            c.getAsJsonArray("has").forEach(f -> has.add(f.getAsString()));
            final Looks.Plant p = new Looks.Plant(c.get("stage").getAsInt(), is(c, "dry"), is(c, "pollinating"), is(c, "enchanted"), is(c, "defended"), is(c, "magical"));
            final JsonArray drawn = new JsonArray();
            for (final Looks.Look l : Looks.plant(r -> has.contains(r.toString()), c.get("id").getAsString(), c.get("model").getAsString(), c.get("place").getAsInt(), p)) {
                final JsonObject o = new JsonObject();
                o.addProperty("model", l.model().toString());
                o.addProperty("placeholder", l.placeholder());
                o.addProperty("withered", l.withered());
                o.addProperty("leaf", l.leaf());
                o.addProperty("head", l.head());
                drawn.add(o);
            }
            looks.add(drawn);
        }
        final JsonArray colours = new JsonArray();
        for (int place = -1; place < asked.get("places").getAsInt(); place++) {
            final JsonArray of = new JsonArray();
            of.add(Looks.leaf(place));
            of.add(Looks.head(place));
            of.add(Looks.alone(place));
            of.add(Looks.withered(Looks.head(place)));
            colours.add(of);
        }
        final JsonObject out = new JsonObject();
        out.add("looks", looks);
        out.add("colours", colours);
        Twin.check("looks", out);
    }

    private static boolean is(final JsonObject o, final String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }
}
