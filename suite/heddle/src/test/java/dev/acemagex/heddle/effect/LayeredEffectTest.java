package dev.acemagex.heddle.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Heddle 0.26.0: effect files of format 2, their layers, curves, colours and cost. */
class LayeredEffectTest {

    private static final float E = 1.0E-4F;

    private static ResourceLocation id(final String s) {
        return ResourceLocation.parse(s);
    }

    private static JsonElement json(final String s) {
        return JsonParser.parseString(s);
    }

    private static LayeredEffect read(final String s) {
        return LayeredEffect.read(json(s), Map.of()).getOrThrow();
    }

    private static EffectLayer layer(final String s) {
        return read("{ \"format\": 2, \"layers\": [ " + s + " ] }").plain().get(0);
    }

    private static String refusal(final String s, final Map<ResourceLocation, JsonElement> library) {
        return LayeredEffect.read(json(s), library).error().orElseThrow(() -> new AssertionError("taken: " + s)).message();
    }

    private static void refused(final String layer, final String part) {
        final String why = refusal("{ \"format\": 2, \"layers\": [ " + layer + " ] }", Map.of());
        assertTrue(why.contains(part), "\"" + why + "\" says nothing of \"" + part + "\"");
        assertTrue(why.startsWith("layers, layer 1: "), "it says where: " + why);
    }

    @Test
    void aMomentIsTheLastPartOfAnEffectsId() {
        assertEquals(Optional.of(new EffectMoment.Part(id("x:fire/bolt"), EffectMoment.FLIGHT)), EffectMoment.split(id("x:fire/bolt/flight")));
        assertEquals(Optional.empty(), EffectMoment.split(id("x:fire/bolt")), "bolt is no moment");
        assertEquals(Optional.empty(), EffectMoment.split(id("x:flight")), "a file named after a moment is a file");
        for (final EffectMoment m : EffectMoment.values()) assertEquals(m, EffectMoment.split(m.in(id("x:a"))).orElseThrow().moment());
    }

    @Test
    void aSpellsFileHoldsItsMoments() {
        final LayeredEffect e = read("{ \"format\": 2, \"moments\": { \"impact\": [ { \"burst\": 3 }, { \"burst\": 4 } ], \"charge\": [ { \"rate\": 20 } ] } }");
        assertEquals(List.of(EffectMoment.CHARGE, EffectMoment.IMPACT), List.copyOf(e.moments().keySet()), "in the order they happen");
        assertEquals(4, e.moments().get(EffectMoment.IMPACT).get(1).burst());
        assertTrue(e.plain().isEmpty());
        assertTrue(LayeredEffect.is(json("{ \"format\": 2 }")));
        assertFalse(LayeredEffect.is(json("{ \"format\": 1 }")));
        assertFalse(LayeredEffect.is(json("{ \"particles\": [] }")), "a file with no format is of the first");
        assertFalse(LayeredEffect.is(json("[ 2 ]")));
    }

    private static LayeredEffect of(final String... moments) {
        return read("{ \"format\": 2, \"moments\": { " + java.util.Arrays.stream(moments).map(m -> "\"" + m + "\": [ { \"burst\": 1, \"life\": 30 } ]")
                .collect(java.util.stream.Collectors.joining(", ")) + " } }");
    }

    @Test
    void aSpellFadesOnce() {
        for (final EffectMoment m : EffectMoment.values()) {
            assertEquals(m == EffectMoment.IMPACT, of("impact", "fade").fadesAfter(m), "a bolt after " + m);
            assertEquals(m == EffectMoment.LINGER, of("impact", "linger", "fade").fadesAfter(m), "a zone after " + m);
            assertEquals(m == EffectMoment.IMPACT, of("fade").fadesAfter(m), "a file with only a fade after " + m);
            assertFalse(of("impact", "linger").fadesAfter(m), "none to follow " + m);
        }
    }

    @Test
    void aFileThatForgotItsFormatIsTold() {
        final String s = "{ \"moments\": { \"impact\": [ { \"burst\": 1 } ] } }";
        assertTrue(LayeredEffect.meant(json(s)));
        assertTrue(refusal(s, Map.of()).contains("\"format\": 2"));
        assertFalse(LayeredEffect.meant(json("{ \"particles\": [] }")), "one of the first format is not ours");
    }

    @Test
    void aShowingGoesFromChargeToFade() {
        final Showing bolt = Showing.of(of("charge", "flight", "impact", "fade"));
        assertEquals(Map.of(EffectMoment.CHARGE, 0, EffectMoment.RELEASE, 30, EffectMoment.FLIGHT, 30, EffectMoment.IMPACT, 46), bolt.begins(), "no zone where it has none");
        assertEquals(46 + 20 + 30, bolt.ends());
        final Showing zone = Showing.of(of("linger", "fade"));
        assertEquals(0, zone.begins().get(EffectMoment.LINGER));
        assertEquals(60 + 20 + 30, zone.ends());
        assertEquals(Map.of(EffectMoment.FLIGHT, 0), Showing.of(of("flight", "impact"), EffectMoment.FLIGHT).begins());
        final Showing plain = Showing.of(read("{ \"format\": 2, \"layers\": [ { \"burst\": 1, \"start\": 5, \"length\": 7, \"life\": 9 } ] }"));
        assertTrue(plain.begins().isEmpty());
        assertEquals(12 + 20 + 9, plain.ends());
    }

    @Test
    void layersAreMadeFromOthersFourDeepAndNoDeeper() {
        final Map<ResourceLocation, JsonElement> library = new java.util.HashMap<>();
        library.put(id("x:l1"), json("{ \"burst\": 3 }"));
        for (int i = 2; i <= 5; i++) library.put(id("x:l" + i), json("{ \"from\": \"x:l" + (i - 1) + "\" }"));
        assertEquals(3, LayeredEffect.read(json("{ \"format\": 2, \"layers\": [ { \"from\": \"x:l4\" } ] }"), library).getOrThrow().plain().get(0).burst());
        assertTrue(refusal("{ \"format\": 2, \"layers\": [ { \"from\": \"x:l5\" } ] }", library).contains("4"));
    }

    @Test
    void whatIsWrongIsSaidInWords() {
        assertTrue(refusal("{ \"format\": 2 }", Map.of()).contains("either moments"));
        assertTrue(refusal("{ \"format\": 2, \"layers\": [ { \"burst\": 1 } ], \"moments\": { \"fade\": [ { \"burst\": 1 } ] } }", Map.of()).contains("either moments"));
        assertTrue(refusal("{ \"format\": 2, \"moments\": { \"explode\": [] } }", Map.of()).contains("explode"));
        assertTrue(refusal("{ \"format\": 2, \"moments\": {} }", Map.of()).contains("at least one of charge"));
        refused("{ }", "burst, a rate or both");
        refused("{ \"burst\": 1, \"colr\": \"gem\" }", "colr");
        refused("{ \"burst\": \"many\" }", "burst is a number");
        refused("{ \"burst\": 2.5 }", "whole number");
        refused("{ \"burst\": 513 }", "0 to 512");
        refused("{ \"rate\": 5, \"every\": 4 }", "there is none");
        refused("{ \"burst\": 1, \"life\": [9, 2] }", "least is above its most");
        refused("{ \"burst\": 1, \"colour\": \"red\" }", "#RRGGBB");
        refused("{ \"burst\": 1, \"shape\": \"cube\" }", "sphere");
        refused("{ \"burst\": 1, \"size\": { \"points\": [[0, 1], [0, 2]] } }", "in order of time");
        refused("{ \"burst\": 1, \"sprite\": \"minecraft:glow\", \"photon\": \"x:y\" }", "sprite and photon");
        refused("{ \"burst\": 1, \"particle\": { \"count\": 2 } }", "with a type");
    }

    @Test
    void bothSpellingsOfColourAreTaken() {
        final int[] a = layer("{ \"burst\": 1, \"colour\": \"#102030\" }").colour().table(0, 0);
        final int[] b = layer("{ \"burst\": 1, \"color\": \"#102030\" }").colour().table(0, 0);
        assertEquals(0x102030, a[0]);
        assertEquals(0x102030, b[0]);
    }

    @Test
    void aLayerIsMadeFromAnother() {
        final Map<ResourceLocation, JsonElement> library = Map.of(
                id("x:sparks"), json("{ \"sprite\": \"minecraft:spark_0\", \"burst\": 12, \"life\": 8, \"color\": \"#FF0000\", \"note\": \"plain\" }"),
                id("x:slow"), json("{ \"from\": \"x:sparks\", \"life\": 40 }"),
                id("x:round"), json("{ \"from\": \"x:round\" }"),
                id("x:broken"), json("{ \"burst\": 1, \"what\": 1 }"));
        final EffectLayer l = LayeredEffect.read(json("{ \"format\": 2, \"layers\": [ { \"from\": \"x:slow\", \"colour\": \"#00FF00\" } ] }"), library).getOrThrow().plain().get(0);
        assertEquals(12, l.burst(), "from two layers down");
        assertEquals(40, l.life().most(), "from the nearer one");
        assertEquals(0x00FF00, l.colour().table(0, 0)[0], "its own over theirs, whichever spelling each has");
        final EffectLayer other = LayeredEffect.read(json("{ \"format\": 2, \"layers\": [ { \"from\": \"x:sparks\", \"photon\": \"x:fx\" } ] }"), library).getOrThrow().plain().get(0);
        assertInstanceOf(EffectLayer.What.Photon.class, other.what(), "a layer that draws something else draws only that");
        assertTrue(refusal("{ \"format\": 2, \"layers\": [ { \"from\": \"x:round\" } ] }", library).contains("made from itself"));
        assertTrue(refusal("{ \"format\": 2, \"layers\": [ { \"from\": \"x:gone\" } ] }", library).contains("assets/x/heddle_layers/gone.json"));
        assertTrue(refusal("{ \"format\": 2, \"layers\": [ { \"from\": \"x:broken\" } ] }", library).contains("in the layer x:broken"));
    }

    @Test
    void aCurveIsANumberAListOrPoints() {
        assertEquals(0.5F, layer("{ \"burst\": 1, \"size\": 0.5 }").size().at(0.7F), E);
        final EffectCurve list = layer("{ \"burst\": 1, \"size\": [0, 2, 1] }").size();
        assertEquals(0, list.at(0), E);
        assertEquals(1, list.at(0.25F), E);
        assertEquals(2, list.at(0.5F), E);
        assertEquals(1, list.at(1), E);
        assertEquals(2, list.most(), E);
        final EffectCurve points = layer("{ \"burst\": 1, \"size\": { \"points\": [[0.25, 1], [0.75, 3]] } }").size();
        assertEquals(1, points.at(0.1F), E, "level before the first point");
        assertEquals(2, points.at(0.5F), E);
        assertEquals(3, points.at(0.9F), E, "and after the last");
        assertEquals(3, points.at(4), E, "past the end is the end");
    }

    @Test
    void aColourComesFromTheGemOrTheWood() {
        final EffectColours gem = layer("{ \"burst\": 1 }").colour();
        assertEquals(0x9B4DFF, gem.table(0xFF9B4DFF, 0)[5], "a layer with no colour is the gem's");
        assertEquals(0xFFFFFF, gem.table(0, 0)[0], "and with no gem white, not black");
        final EffectColours wood = layer("{ \"burst\": 1, \"colour\": \"wood\" }").colour();
        assertEquals(0xC98A4B, wood.table(0x9B4DFF, 0xFFC98A4B)[0]);
        assertEquals(0x9B4DFF, wood.table(0x9B4DFF, 0)[0], "no wood: the gem's");
        final int[] fades = layer("{ \"burst\": 1, \"colour\": [ { \"of\": \"gem\", \"towards\": \"#FFFFFF\", \"by\": 1 }, \"gem\", \"#000000\" ] }").colour().table(0x204060, 0);
        assertEquals(33, fades.length);
        assertEquals(0xFFFFFF, fades[0]);
        assertEquals(0x204060, fades[16]);
        assertEquals(0x102030, fades[24]);
        assertEquals(0x000000, fades[32]);
    }

    @Test
    void theCostIsWhatIsThereAtOnce() {
        assertEquals(20, layer("{ \"burst\": 20, \"life\": 10 }").peak(0));
        // 40 a second for as long as one lives, a second: 40, however long the moment
        assertEquals(40, layer("{ \"rate\": 40, \"life\": 20 }").peak(200));
        assertEquals(20, layer("{ \"rate\": 40, \"life\": 20 }").peak(0), "a moment that does not last lets go for half a second");
        // every 5 ticks, each there for 20: at 0, 5, 10 and 15
        assertEquals(12, layer("{ \"burst\": 3, \"every\": 5, \"life\": 20 }").peak(100));
        assertEquals(EffectLayer.MAX_SPRITES, layer("{ \"rate\": 2000, \"life\": 200 }").peak(400));
        final List<EffectLayer> both = List.of(layer("{ \"burst\": 10, \"size\": 2 }"), layer("{ \"photon\": \"x:y\" }"));
        final LayeredEffect.Cost c = LayeredEffect.Cost.of(both, 0);
        assertEquals(10, c.sprites());
        assertEquals(40, c.cover(), 1.0E-3);
        assertEquals("2 layers, up to 10 sprites, 40.0 square blocks of blending, and 1 Photon effect, not counted", c.line());
    }

    @Test
    void oneBadFileLeavesTheOthers() {
        final LayeredEffect.Library l = LayeredEffect.Library.read(Map.of(id("x:good"), json("{ \"format\": 2, \"layers\": [ { \"burst\": 1 } ] }"),
                id("x:bad"), json("{ \"format\": 2, \"layers\": 7 }")), Map.of());
        assertEquals(List.of(id("x:good")), List.copyOf(l.effects().keySet()));
        assertEquals(List.of(id("x:bad")), List.copyOf(l.refused().keySet()));
    }
}
