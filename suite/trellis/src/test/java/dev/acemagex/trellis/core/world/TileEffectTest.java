package dev.acemagex.trellis.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.core.rules.TileState;
import dev.acemagex.trellis.core.rules.TileState.Top;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** Which burst a tile's change makes, and that each has a sound and its subtitle. */
class TileEffectTest {

    private static final TileState SOIL = TileState.soil(false);
    private static final Top.Plant PLANT = new Top.Plant("mypack:dewcap", 1, false, false, false, false, false);

    private static void makes(final TileEffect effect, final Top was, final Top now) {
        assertEquals(Optional.ofNullable(effect), TileEffect.of(SOIL.withTop(was), SOIL.withTop(now)), was + " to " + now);
    }

    @Test
    void eachChangeOfATileHasItsBurst() {
        assertEquals(Optional.of(TileEffect.TILLED), TileEffect.of(SOIL, SOIL.withTilled(true)));
        assertEquals(Optional.of(TileEffect.RING), TileEffect.of(SOIL, SOIL.withRing(true)));
        makes(TileEffect.CRACKED, new Top.Rock(3), new Top.Rock(2));
        makes(TileEffect.CLEARED, new Top.Rock(1), Top.NONE);
        makes(TileEffect.CLEARED, new Top.Grass(true), new Top.Grass(false));
        makes(TileEffect.WEED_ROSE, Top.NONE, new Top.Weed("mypack:bramble", 2));
        makes(TileEffect.WEED_HIT, new Top.Weed("mypack:bramble", 2), new Top.Weed("mypack:bramble", 1));
        makes(TileEffect.CLEARED, new Top.Weed("mypack:bramble", 1), Top.NONE);
        makes(TileEffect.PLANTED, Top.NONE, PLANT);
        makes(TileEffect.GONE, PLANT, Top.NONE);
        makes(TileEffect.WEED_ROSE, PLANT, new Top.Weed("mypack:bramble", 2));
    }

    @Test
    void eachChangeOfAPlantHasItsBurst() {
        makes(TileEffect.GREW, PLANT, new Top.Plant("mypack:dewcap", 2, false, false, false, false, false));
        makes(TileEffect.HARVESTED, new Top.Plant("mypack:dewcap", 3, false, false, true, false, false), new Top.Plant("mypack:dewcap", 0, false, false, true, false, false));
        makes(TileEffect.WITHERED, PLANT, new Top.Plant("mypack:dewcap", 1, true, false, false, false, false));
        makes(TileEffect.WATERED, new Top.Plant("mypack:dewcap", 1, true, false, false, false, false), PLANT);
        makes(TileEffect.POLLINATING, PLANT, new Top.Plant("mypack:dewcap", 1, false, true, false, false, false));
        makes(TileEffect.ENCHANTED, PLANT, new Top.Plant("mypack:dewcap", 1, false, false, true, false, false));
    }

    @Test
    void whatNobodyNeedToldMakesNone() {
        makes(null, PLANT, PLANT);
        makes(null, PLANT, new Top.Plant("mypack:dewcap", 1, false, false, false, true, false));
        makes(null, new Top.Plant("mypack:dewcap", 1, false, true, false, false, false), PLANT);
        assertEquals(Optional.empty(), TileEffect.of(SOIL.withTilled(true), SOIL), "tilled ground that falls back");
    }

    @Test
    void aFieldHarvestedAtOnceIsHeardAFewTimes() {
        for (final long tick : new long[] { 100, 101 }) {
            int heard = 0;
            for (int i = 0; i < 50; i++) if (TileEffect.HARVESTED.heard(tick)) heard++;
            assertEquals(TileEffect.HEARD_AT_ONCE, heard, "in tick " + tick);
        }
        assertFalse(TileEffect.GREW.heard(100), "growth is never heard");
    }

    @Test
    void everySoundIsNamedAndSubtitled() throws Exception {
        final JsonObject sounds = json("/assets/trellis/sounds.json");
        final JsonObject words = json("/assets/trellis/lang/en_us.json");
        final Set<String> wanted = new TreeSet<>(Set.of("pest.hit", "pest.gone"));
        for (final TileEffect e : TileEffect.values()) if (e != TileEffect.GREW) wanted.add("tile." + e.key());
        assertEquals(wanted, new TreeSet<>(sounds.keySet()));
        for (final String s : wanted) {
            final String subtitle = sounds.getAsJsonObject(s).get("subtitle").getAsString();
            assertTrue(words.has(subtitle), subtitle + " has no words");
        }
    }

    private static JsonObject json(final String path) throws Exception {
        try (Reader r = new InputStreamReader(TileEffectTest.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        }
    }
}
