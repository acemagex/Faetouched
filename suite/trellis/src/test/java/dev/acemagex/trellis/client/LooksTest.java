package dev.acemagex.trellis.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.trellis.TestData;
import dev.acemagex.trellis.client.Looks.Look;
import dev.acemagex.trellis.client.Looks.Plant;
import dev.acemagex.trellis.core.world.TileBlocks;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverride;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.Property;
import org.junit.jupiter.api.Test;

/** What each tile is drawn with: a file for every state, a species' own before a placeholder, and no two placeholders alike. */
class LooksTest {

    /** The most sides a placeholder may have, its marks with it: what 500 plants cost is counted by them (docs/architecture.md, "What a garden costs to draw"). */
    private static final int MOST_SIDES = 130;
    private static final Predicate<ResourceLocation> NOTHING = r -> false;
    private static final Plant YOUNG = new Plant(1, false, false, false, false, false);

    /** Each block's own properties; {@code held}, which every one has, changes no look. */
    private static final Map<String, List<Property<?>>> STATES = Map.of(
            "soil", List.of(TileBlocks.TILLED, TileBlocks.RING, TileBlocks.EDGE),
            "rock", List.of(TileBlocks.SIZE),
            "grass", List.of(TileBlocks.TALL),
            "weed", List.of(TileBlocks.HEALTH),
            "plant", List.of(TileBlocks.STAGE, TileBlocks.DRY, TileBlocks.POLLINATING, TileBlocks.ENCHANTED, TileBlocks.DEFENDED, TileBlocks.MAGICAL),
            "obstacle", List.of(TileBlocks.VARIANT));

    private static Look first(final Predicate<ResourceLocation> has, final String model, final Plant p) {
        return Looks.plant(has, "mypack:herbs/dewcap", model, 3, p).get(0);
    }

    private static Predicate<ResourceLocation> only(final String... files) {
        return r -> List.of(files).contains(r.toString());
    }

    @Test
    void aSpeciesOwnModelComesBeforeAPlaceholder() {
        final Look own = first(only("mypack:trellis/plant/dewcap_1"), "dewcap", YOUNG);
        assertEquals("mypack:trellis/plant/dewcap_1", own.model().toString());
        assertTrue(!own.placeholder() && !own.withered());
        assertEquals("other:trellis/plant/cap_1", first(only("other:trellis/plant/cap_1"), "other:cap", YOUNG).model().toString(), "another mod's model by its full name");
        // a stage not drawn yet is a placeholder, whatever the others are
        assertTrue(first(only("mypack:trellis/plant/dewcap_0", "mypack:trellis/plant/dewcap_dry"), "dewcap", YOUNG).placeholder());
        assertEquals("mypack:trellis/plant/herbs/dewcap_1", first(only("mypack:trellis/plant/herbs/dewcap_1"), "", YOUNG).model().toString(), "a file that names no model goes by its own ID");
        for (final String broken : List.of("Not A Path", "Up:per")) assertTrue(first(r -> true, broken, YOUNG).placeholder(), broken + " is no model's name");
        assertTrue(Looks.plant(r -> true, "", "", -1, YOUNG).get(0).placeholder(), "a plant that has not been told its species");
    }

    @Test
    void aDryPlantHasItsOwnModelOrDroops() {
        final Plant dry = new Plant(1, true, false, false, false, false);
        final Look drawn = first(only("mypack:trellis/plant/dewcap_1", "mypack:trellis/plant/dewcap_dry"), "dewcap", dry);
        assertEquals("mypack:trellis/plant/dewcap_dry", drawn.model().toString());
        assertTrue(!drawn.withered(), "drawn dry already");
        final Look browned = first(only("mypack:trellis/plant/dewcap_1"), "dewcap", dry);
        assertEquals("mypack:trellis/plant/dewcap_1", browned.model().toString());
        assertTrue(browned.withered());
        assertTrue(first(NOTHING, "dewcap", dry).withered());
        assertEquals(0x8A6B3C, Looks.withered(0x8A6B3C));
        assertNotEquals(0xFFFFFF, Looks.withered(0xFFFFFF));
    }

    @Test
    void marksAreDrawnBesideThePlant() {
        final List<Look> all = Looks.plant(NOTHING, "mypack:dewcap", "dewcap", 0, new Plant(3, true, true, true, true, true));
        assertEquals(List.of("trellis:trellis/plant/placeholder/bell_3", "trellis:trellis/mark/enchanted", "trellis:trellis/mark/defended",
                "trellis:trellis/mark/pollinating", "trellis:trellis/mark/magical"), all.stream().map(l -> l.model().toString()).toList());
        assertEquals(1, Looks.plant(NOTHING, "mypack:dewcap", "dewcap", 0, YOUNG).size());
    }

    @Test
    void aWeedIsDrawnByTheHitsItStillWants() {
        assertEquals("mypack:trellis/weed/bramble_2", Looks.weed(only("mypack:trellis/weed/bramble_2", "mypack:trellis/weed/bramble"), "mypack:bramble", "bramble", 0, 2).model().toString());
        assertEquals("mypack:trellis/weed/bramble", Looks.weed(only("mypack:trellis/weed/bramble"), "mypack:bramble", "bramble", 0, 2).model().toString());
        assertEquals("trellis:trellis/weed/placeholder/health_2", Looks.weed(NOTHING, "mypack:bramble", "bramble", 0, 2).model().toString());
    }

    @Test
    void noTwoSpeciesLookTheSame() {
        final Plant grown = new Plant(3, false, false, false, false, false);
        // more than the test data's, as a pack's list may be: eight of each shape
        final int n = Math.max(32, TestData.data().species().size());
        final List<Look> looks = new ArrayList<>();
        for (int i = 0; i < n; i++) looks.add(Looks.plant(NOTHING, "mypack:p" + i, "p" + i, i, grown).get(0));
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                final Look a = looks.get(i), b = looks.get(j);
                assertTrue(!a.model().equals(b.model()) || apart(a.head(), b.head()) > 60, i + " and " + j + " have one shape and nearly one colour");
            }
        }
    }

    /** The game takes the last override whose number the item reaches. */
    @Test
    void aSeedHasTheShapeOfItsPlant() {
        final BlockModel seed = read("trellis:item/seed");
        final Set<String> pictures = new HashSet<>();
        for (int shape = 0; shape < Looks.HEADS.size(); shape++) {
            String model = "trellis:item/seed";
            for (final ItemOverride o : seed.getOverrides()) {
                for (final ItemOverride.Predicate p : o.getPredicates().toList()) {
                    assertEquals(SeedLook.SHAPE, p.getProperty());
                    if (SeedLook.part(shape) >= p.getValue()) model = o.getModel().toString();
                }
            }
            assertEquals(shape == 0 ? "trellis:item/seed" : "trellis:item/seed_" + Looks.HEADS.get(shape), model);
            final BlockModel read = read(model);
            assertTexture(model, read, "layer0");
            pictures.add(read.getMaterial("layer0").texture().toString());
        }
        assertEquals(Looks.HEADS.size(), pictures.size());
    }

    @Test
    void noTwoWeedsLookTheSame() {
        final List<Look> looks = new ArrayList<>();
        for (int i = 0; i < 8; i++) looks.add(Looks.weed(NOTHING, "mypack:w" + i, "w" + i, i, 4));
        for (int i = 0; i < 8; i++) {
            for (int j = i + 1; j < 8; j++) assertTrue(apart(looks.get(i).head(), looks.get(j).head()) > 60, "weeds " + i + " and " + j + " have nearly one colour");
        }
    }

    /** How far apart two colours are, in the most different of red, green and blue. */
    private static int apart(final int a, final int b) {
        int most = 0;
        for (int shift = 0; shift <= 16; shift += 8) most = Math.max(most, Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)));
        return most;
    }

    // ---- the files -----------------------------------------------------------------------------------------------

    private static JsonObject json(final String path) {
        try (InputStream in = LooksTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (final IOException e) {
            throw new AssertionError(path, e);
        }
    }

    private static String file(final String model) {
        final ResourceLocation id = ResourceLocation.parse(model);
        return "/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json";
    }

    /** Every combination of a block's properties, each as name to value. */
    private static List<Map<String, String>> states(final List<Property<?>> properties) {
        List<Map<String, String>> out = List.of(Map.of());
        for (final Property<?> p : properties) {
            final List<Map<String, String>> next = new ArrayList<>();
            for (final Map<String, String> had : out) {
                for (final String v : values(p)) {
                    final Map<String, String> with = new LinkedHashMap<>(had);
                    with.put(p.getName(), v);
                    next.add(with);
                }
            }
            out = next;
        }
        return out;
    }

    private static <T extends Comparable<T>> List<String> values(final Property<T> p) {
        return p.getPossibleValues().stream().map(p::getName).toList();
    }

    private static boolean matches(final JsonObject when, final Map<String, String> state) {
        for (final Map.Entry<String, JsonElement> e : when.entrySet()) {
            assertTrue(state.containsKey(e.getKey()), "there is no property " + e.getKey());
            if (!e.getValue().getAsString().equals(state.get(e.getKey()))) return false;
        }
        return true;
    }

    private static JsonObject when(final String variant) {
        final JsonObject o = new JsonObject();
        for (final String part : variant.split(",")) {
            if (!part.isEmpty()) o.addProperty(part.substring(0, part.indexOf('=')), part.substring(part.indexOf('=') + 1));
        }
        return o;
    }

    /** The models one state of a block is drawn with, as the game picks them from its file. */
    private static List<String> models(final String block, final Map<String, String> state) {
        final JsonObject file = json("/assets/trellis/blockstates/" + block + ".json");
        final List<String> out = new ArrayList<>();
        if (file.has("variants")) {
            for (final Map.Entry<String, JsonElement> v : file.getAsJsonObject("variants").entrySet()) {
                if (matches(when(v.getKey()), state)) out.add(v.getValue().getAsJsonObject().get("model").getAsString());
            }
            assertEquals(1, out.size(), block + state + " is drawn by " + out);
            return out;
        }
        for (final JsonElement part : file.getAsJsonArray("multipart")) {
            if (matches(part.getAsJsonObject().getAsJsonObject("when"), state)) out.add(part.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
        }
        assertTrue(!out.isEmpty(), block + state + " is drawn by nothing");
        return out;
    }

    @Test
    void everyStateHasAModelFile() {
        for (final Map.Entry<String, List<Property<?>>> block : STATES.entrySet()) {
            final Set<List<String>> looks = new HashSet<>();
            for (final Map<String, String> state : states(block.getValue())) {
                final List<String> models = models(block.getKey(), state);
                for (final String m : models) json(file(m));
                looks.add(models);
            }
            final int different = switch (block.getKey()) {
                // bare, tilled and edge, each with a ring or without
                case "soil" -> 6;
                case "rock", "obstacle" -> 3;
                case "grass" -> 2;
                // by the kind in their block entity: see the placeholders below
                default -> 1;
            };
            assertEquals(different, looks.size(), block.getKey() + "'s states look different");
        }
    }

    @Test
    void everyPlaceholderIsAModelTheGameReads() {
        final Set<String> used = new TreeSet<>();
        int most = 0;
        for (int place = -1; place < Looks.HEADS.size(); place++) {
            for (final Map<String, String> s : states(STATES.get("plant"))) {
                final Plant p = new Plant(Integer.parseInt(s.get("stage")), on(s, "dry"), on(s, "pollinating"), on(s, "enchanted"), on(s, "defended"), on(s, "magical"));
                int sides = 0;
                for (final Look l : Looks.plant(NOTHING, "mypack:p", "p", place, p)) {
                    used.add(l.model().toString());
                    sides += sides(l.model().toString());
                }
                most = Math.max(most, sides);
            }
            for (int health = 1; health <= 4; health++) used.add(Looks.weed(NOTHING, "mypack:w", "w", place, health).model().toString());
        }
        assertEquals(2 + 2 * Looks.HEADS.size() + 4 + 4, used.size());
        assertTrue(most <= MOST_SIDES, "a plant with every mark has " + most + " sides");
        for (final String block : STATES.keySet()) for (final Map<String, String> s : states(STATES.get(block))) used.addAll(models(block, s));
        used.addAll(List.of("trellis:item/rock", "trellis:item/obstacle"));
        for (final String m : used) {
            // the game's own reader, which throws for a box or a turn it does not allow
            final BlockModel read = read(m);
            read.resolveParents(parent -> read(parent.toString()));
            assertTrue(!read.getElements().isEmpty(), m + " draws nothing");
            read.getElements().forEach(e -> e.faces.values().forEach(f -> assertTexture(m, read, f.texture())));
            assertTexture(m, read, "#particle");
        }
    }

    private static BlockModel read(final String model) {
        return BlockModel.fromString(json(file(model)).toString());
    }

    /** The texture a face names, by whatever model of the line gives it, is a file. */
    private static void assertTexture(final String model, final BlockModel read, final String name) {
        assertTrue(read.hasTexture(name), model + " has no texture " + name);
        final ResourceLocation id = read.getMaterial(name).texture();
        assertNotNull(LooksTest.class.getResource("/assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png"), model + " names a texture there is not: " + id);
    }

    private static boolean on(final Map<String, String> state, final String property) {
        return state.get(property).equals("true");
    }

    private static int sides(final String model) {
        int n = 0;
        final JsonArray elements = json(file(model)).getAsJsonArray("elements");
        for (final JsonElement e : elements) n += e.getAsJsonObject().getAsJsonObject("faces").size();
        return n;
    }
}
