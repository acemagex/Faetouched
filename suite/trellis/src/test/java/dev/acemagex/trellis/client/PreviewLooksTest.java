package dev.acemagex.trellis.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.acemagex.trellis.Recorded;
import dev.acemagex.trellis.client.Looks.Look;
import dev.acemagex.trellis.core.world.Names;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** Which model a plant or a weed is drawn with, in which colours, and what a plant is called, for the plant editor ({@link Recorded}). */
class PreviewLooksTest {

    @Test
    void theRecordedLooksAreWhatTheyWere() {
        Recorded.hold("looks", c -> {
            final JsonArray out = new JsonArray();
            final Set<String> has = new HashSet<>();
            if (c.has("has")) for (final JsonElement e : c.getAsJsonArray("has")) has.add(e.getAsString());
            final String id = c.has("id") ? c.get("id").getAsString() : "";
            final String model = c.has("model") ? c.get("model").getAsString() : "";
            switch (c.get("ask").getAsString()) {
                case "plant" -> {
                    for (int stage = 0; stage < 4; stage++) {
                        for (final boolean dry : new boolean[] { false, true }) {
                            out.add(line(Looks.plant(m -> has.contains(m.toString()), id, model, c.get("place").getAsInt(),
                                    new Looks.Plant(stage, dry, false, false, false, false)).get(0)));
                        }
                    }
                }
                case "weed" -> {
                    for (int health = 1; health <= 4; health++) out.add(line(Looks.weed(m -> has.contains(m.toString()), id, model, c.get("place").getAsInt(), health)));
                }
                case "colours" -> {
                    for (int place = -1; place < c.get("places").getAsInt(); place++) {
                        out.add(place + " " + hex(Looks.leaf(place)) + " " + hex(Looks.head(place)) + " " + hex(Looks.alone(place)) + " " + hex(Looks.withered(Looks.head(place))));
                    }
                }
                case "name" -> {
                    final TranslatableContents t = (TranslatableContents) Names.species(id).getContents();
                    out.add(t.getKey() + " = " + t.getFallback());
                }
                default -> throw new IllegalArgumentException(c.get("ask").getAsString());
            }
            return out;
        });
    }

    private static String line(final Look l) {
        return l.model() + (l.placeholder() ? " stand-in" : "") + (l.withered() ? " withered" : "") + " " + hex(l.leaf()) + " " + hex(l.head());
    }

    private static String hex(final int colour) {
        return Integer.toHexString(colour);
    }
}
