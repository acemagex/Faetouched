package dev.acemagex.lode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.lode.data.VeinFile;
import dev.acemagex.lode.gen.OreParams;
import org.junit.jupiter.api.Test;

/** The data file's reading (sketch section 2), with strings standing in for the game's holder sets and blocks. */
class VeinFileTest {

    static final Codec<VeinFile<String, String, String>> CODEC = VeinFile.codec(Codec.STRING, Codec.STRING, Codec.STRING);

    static final String EXAMPLE = """
            {
              "chance": 6,
              "count": 1,
              "size": { "min": 8, "typical": 28, "max": 48 },
              "height": { "min": 8, "max": 80, "shape": "uniform" },
              "biomes": "#minecraft:is_overworld",
              "hosts": [ { "host": "#minecraft:stone_ore_replaceables", "vein": "mypack:tin_vein" } ],
              "spacing": 2,
              "cover": 1,
              "shape": "round",
              "tries": 20
            }""";

    static DataResult<VeinFile<String, String, String>> read(final String json) {
        final JsonElement e = JsonParser.parseString(json);
        return CODEC.parse(JsonOps.INSTANCE, e);
    }

    /** The example with one key's text replaced. */
    static String with(final String from, final String to) {
        assertTrue(EXAMPLE.contains(from), "the example holds " + from);
        return EXAMPLE.replace(from, to);
    }

    @Test
    void readsTheExample() {
        final VeinFile<String, String, String> f = read(EXAMPLE).getOrThrow();
        final OreParams o = f.params();
        assertEquals(6, o.chance());
        assertEquals(28, o.sizeTypical());
        assertEquals(80, o.heightMax());
        assertEquals("mypack:tin_vein", f.hosts().get(0).vein());
        assertEquals(1, o.margin());
    }

    @Test
    void fillsDefaults() {
        final String bare = """
                { "chance": 8, "size": { "min": 8, "typical": 20, "max": 40 }, "height": { "min": -48, "max": 0 },
                  "biomes": "#minecraft:is_overworld", "hosts": [ { "host": "#minecraft:deepslate_ore_replaceables", "vein": "mypack:v" } ] }""";
        final OreParams o = read(bare).getOrThrow().params();
        assertEquals(1, o.count());
        assertEquals(2, o.spacing());
        assertEquals(1, o.cover());
        assertEquals(20, o.tries());
        assertTrue(!o.stringy() && !o.heightTriangle());
    }

    @Test
    void refusesWhatTheSketchRefuses() {
        final String[][] bad = {
                {"\"chance\": 6", "\"chance\": 0"},
                {"\"count\": 1", "\"count\": 9"},
                {"\"min\": 8, \"typical\"", "\"min\": 7, \"typical\""},
                {"\"max\": 48", "\"max\": 65"},
                {"\"typical\": 28", "\"typical\": 50"},
                {"\"height\": { \"min\": 8, \"max\": 80", "\"height\": { \"min\": 81, \"max\": 80"},
                {"\"shape\": \"uniform\"", "\"shape\": \"bell\""},
                {"\"spacing\": 2", "\"spacing\": 1"},
                {"\"cover\": 1", "\"cover\": 5"},
                {"\"shape\": \"round\"", "\"shape\": \"square\""},
                {"\"tries\": 20", "\"tries\": 0"},
                {"\"tries\": 20", "\"tries\": 20, \"colour\": \"red\""},
                {"\"max\": 48 }", "\"max\": 48, \"mean\": 30 }"},
                {"\"vein\": \"mypack:tin_vein\" }", "\"vein\": \"mypack:tin_vein\", \"weight\": 2 }"},
                {"[ { \"host\": \"#minecraft:stone_ore_replaceables\", \"vein\": \"mypack:tin_vein\" } ]", "[]"},
        };
        for (final String[] b : bad) {
            final DataResult<VeinFile<String, String, String>> r = read(with(b[0], b[1]));
            assertTrue(r.error().isPresent(), "refused: " + b[1]);
        }
        // Control: the same machinery reads the unchanged example.
        assertTrue(read(EXAMPLE).result().isPresent());
    }
}
