package dev.acemagex.qualia.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The look file's reader, with no game (suite/qualia/docs/look-tints.md): each part, every default, every refusal naming the file. */
class LookReaderTest {

    static final QualeSet SET = new QualeSet(List.of(
            TestQualia.quale("m:coat", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"silver\",\"moonlit\"]},\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:vigour", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:edge", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}"),
            TestQualia.quale("m:grade", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"poor\",\"plain\",\"fine\"]},\"default\":\"plain\",\"carriers\":[\"entity\"]}")));
    static final ParticleOptions FLAME = () -> null;
    static final LookReader.Bind BIND = new LookReader.Bind(SET.lookup(), rl -> rl.getNamespace().equals("minecraft"),
            j -> j.isJsonPrimitive() && j.getAsString().equals("minecraft:flame") ? DataResult.success(FLAME) : DataResult.error(() -> "no particle " + j),
            LookReaderTest::text);

    /** A stand-in for the game's component codec, which needs a bootstrapped game: a string or {"translate": key}. */
    static DataResult<Component> text(final JsonElement j) {
        if (j.isJsonPrimitive() && j.getAsJsonPrimitive().isString()) return DataResult.success(Component.literal(j.getAsString()));
        if (j.isJsonObject() && j.getAsJsonObject().has("translate")) return DataResult.success(Component.translatable(j.getAsJsonObject().get("translate").getAsString()));
        return DataResult.error(() -> "not a text component: " + j);
    }
    static final ResourceLocation ID = TestQualia.id("pack:cow_coat");

    static DataResult<LookFile> read(final String json) {
        return LookReader.read(ID, JsonParser.parseString(json), BIND);
    }

    static DataResult<LookFile> form(final String json) {
        return LookReader.read(ID, JsonParser.parseString(json), null);
    }

    static LookFile ok(final String json) {
        final DataResult<LookFile> r = read(json);
        r.error().ifPresent(e -> {
            throw new AssertionError(e.message());
        });
        return r.getOrThrow();
    }

    static String refused(final DataResult<LookFile> r) {
        assertTrue(r.error().isPresent(), "expected a refusal");
        final String m = r.error().get().message();
        assertTrue(m.startsWith("pack:qualia/look/cow_coat.json: "), m);
        return m;
    }

    static final String HEAD = "{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\",\"#minecraft:cows\"]},";

    @Test
    void readsEveryList() {
        final LookFile f = ok(HEAD
                + "\"tint\":[{\"when\":{\"has\":\"silver\"},\"colour\":\"#C8CCD8\"}],"
                + "\"overlays\":[{\"when\":{\"has\":\"moonlit\"},\"texture\":\"pack:textures/entity/cow_moonlit.png\",\"render\":\"emissive\"}],"
                + "\"glow\":[{\"colour\":\"#A0B8FF\"}],"
                + "\"particles\":[{\"particle\":\"minecraft:flame\",\"every\":10}],"
                + "\"name\":[{\"text\":{\"translate\":\"pack.silver\"},\"show\":\"always\"}]}");
        assertEquals(TestQualia.id("m:coat"), f.quale());
        assertEquals(java.util.Set.of(TestQualia.id("minecraft:cow")), f.types());
        assertEquals(java.util.Set.of(TestQualia.id("minecraft:cows")), f.tags());
        assertEquals(0xC8CCD8, f.tints().get(0).rgb());
        assertEquals(Recolour.Mode.MULTIPLY, f.tints().get(0).mode());
        assertTrue(f.tints().get(0).when().isPresent());
        assertEquals(LookFile.Render.EMISSIVE, f.overlays().get(0).render());
        assertEquals(0xA0B8FF, f.glows().get(0).rgb().getAsInt());
        assertEquals(FLAME, f.particles().get(0).particle());
        assertFalse(f.particles().get(0).onGain());
        assertEquals(LookFile.Show.ALWAYS, f.names().get(0).show());
    }

    @Test
    void theDefaults() {
        final LookFile f = ok(HEAD
                + "\"tint\":[{\"colour\":\"#808080\"}],"
                + "\"overlays\":[{\"texture\":\"pack:textures/entity/x.png\"}],"
                + "\"glow\":[{}],"
                + "\"name\":[{\"text\":\"Plain\"}]}");
        assertEquals(Recolour.Mode.MULTIPLY, f.tints().get(0).mode());
        assertTrue(f.tints().get(0).when().isEmpty());
        assertEquals(LookFile.Render.CUTOUT, f.overlays().get(0).render());
        assertTrue(f.glows().get(0).rgb().isEmpty());
        assertEquals(LookFile.Show.LOOKED_AT, f.names().get(0).show());
    }

    static final String SHEEP = "{\"format\":1,\"quale\":\"m:grade\",\"on\":{\"entities\":[\"minecraft:sheep\"]},";

    @Test
    void readsAFleece() {
        final LookFile f = ok(SHEEP + "\"fleece\":[{\"when\":{\"exactly\":\"fine\"},\"texture\":\"pack:textures/entity/sheep/fine.png\"},{\"texture\":\"pack:textures/entity/sheep/any.png\"}]}");
        assertEquals(List.of("pack:textures/entity/sheep/fine.png", "pack:textures/entity/sheep/any.png"), f.fleeces().stream().map(w -> w.texture().orElseThrow().toString()).toList());
        assertTrue(f.fleeces().get(0).when().isPresent());
        assertTrue(f.fleeces().get(1).when().isEmpty());
        assertTrue(ok(HEAD + "\"glow\":[{}]}").fleeces().isEmpty());
    }

    @Test
    void readsHowMuchThicker() {
        final LookFile f = ok(SHEEP + "\"fleece\":[{\"texture\":\"pack:textures/a.png\"},{\"texture\":\"pack:textures/a.png\",\"thicker\":0.5},{\"texture\":\"pack:textures/a.png\",\"thicker\":2}]}");
        assertEquals(List.of(0F, 0.5F, 2F), f.fleeces().stream().map(LookFile.Fleece::thicker).toList());
        for (final String no : List.of("0", "-1", "2.01", "\"1\"", "null", "true", "[1]")) {
            assertTrue(refused(read(SHEEP + "\"fleece\":[{\"texture\":\"pack:textures/a.png\",\"thicker\":" + no + "}]}")).contains("\"fleece\"[0]: \"thicker\" is a number of pixels above 0 and at most 2"), no);
        }
    }

    @Test
    void readsHowTheWoolsColourIsShifted() {
        final LookFile f = ok(SHEEP + "\"fleece\":[{\"colourise\":{\"lighter\":6,\"richer\":-12.5,\"warmer\":100}},{\"colorize\":{\"warmer\":-3}},{\"colourise\":{\"paler\":-6.5}},{\"thicker\":1}]}");
        assertEquals(List.of(new FleeceColour(0, 6, -12.5F, 100), new FleeceColour(0, 0, 0, -3), new FleeceColour(-6.5F, 0, 0, 0), FleeceColour.SAME), f.fleeces().stream().map(LookFile.Fleece::colour).toList());
        assertTrue(f.fleeces().stream().allMatch(w -> w.texture().isEmpty()));
        // none of them names a texture, so none can be missing
        assertEquals(f, f.withFleecesThatExist(t -> false, t -> org.junit.jupiter.api.Assertions.fail(t.toString())));
        for (final String no : List.of("100.5", "-101", "\"1\"", "null", "true")) {
            assertTrue(refused(read(SHEEP + "\"fleece\":[{\"colourise\":{\"lighter\":" + no + "}}]}")).contains("\"fleece\"[0]: \"lighter\" is a number from -100 to 100"), no);
        }
        for (final String no : List.of("{}", "\"#FFFFFF\"", "6", "null")) {
            assertTrue(refused(read(SHEEP + "\"fleece\":[{\"colourise\":" + no + "}]}")).contains("\"colourise\" is an object with one or more of"), no);
        }
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"colourise\":{\"brighter\":6}}]}")).contains("unknown key \"brighter\""));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"colourise\":{\"lighter\":6},\"colorize\":{\"lighter\":6}}]}")).contains("two spellings of one key"));
    }

    @Test
    void fleeceRefusals() {
        assertTrue(refused(read(SHEEP + "\"fleece\":[]}")).contains("one or more entries"));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{}]}")).contains("\"fleece\"[0]: a fleece entry has at least one of \"texture\", \"colourise\" and \"thicker\""));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"when\":{\"exactly\":\"fine\"}}]}")).contains("at least one of"));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"texture\":null,\"thicker\":1}]}")).contains("\"fleece\"[0]: \"texture\" is a texture's full path"));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"texture\":\"pack:entity/sheep/fine\"}]}")).contains(".png"));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"texture\":\"pack:textures/a.png\",\"render\":\"cutout\"}]}")).contains("unknown key \"render\""));
        assertTrue(refused(read(SHEEP + "\"fleece\":[{\"when\":{\"exactly\":\"superb\"},\"texture\":\"pack:textures/a.png\"}]}")).contains("\"fleece\"[0]"));
        // the form check (no definitions) refuses a wrong texture too
        refused(form(SHEEP + "\"fleece\":[{\"texture\":\"fine\"}]}"));
    }

    @Test
    void aFleeceWhoseTextureIsMissingIsLeftOutAlone() {
        final LookFile f = ok(SHEEP + "\"fleece\":[{\"texture\":\"pack:textures/gone.png\"},{\"texture\":\"pack:textures/there.png\"}],\"glow\":[{}]}");
        final List<String> missing = new java.util.ArrayList<>();
        final LookFile g = f.withFleecesThatExist(t -> t.getPath().endsWith("there.png"), t -> missing.add(t.toString()));
        assertEquals(List.of("pack:textures/gone.png"), missing);
        assertEquals(List.of("pack:textures/there.png"), g.fleeces().stream().map(w -> w.texture().orElseThrow().toString()).toList());
        assertEquals(f.glows(), g.glows());
        assertEquals(f.id(), g.id());
        assertEquals(f, f.withFleecesThatExist(t -> true, t -> missing.add(t.toString())));
        assertEquals(1, missing.size());
    }

    @Test
    void byIsGone() {
        // suite/qualia/docs/look-tints.md: refused with the reason, before the bare unknown-key refusal, whatever its value
        for (final String by : new String[] {"vertex", "colour", "model"}) {
            assertTrue(refused(read(HEAD + "\"tint\":[{\"colour\":\"#808080\",\"by\":\"" + by + "\"}]}")).contains("\"by\" is gone in 0.7.0"), by);
        }
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"colourise\",\"colour\":\"#808080\",\"by\":\"vertex\"}]}")).contains("\"by\" is gone in 0.7.0"));
        refused(form(HEAD + "\"tint\":[{\"colour\":\"#808080\",\"by\":\"vertex\"}]}"));
    }

    @Test
    void tintModes() {
        // the multiply is the default; colourise needs a colour; hue_shift needs degrees and may carry a stand-in colour
        assertEquals(Recolour.Mode.MULTIPLY, ok(HEAD + "\"tint\":[{\"colour\":\"#808080\"}]}").tints().get(0).mode());
        final LookFile.Tint c = ok(HEAD + "\"tint\":[{\"mode\":\"colourise\",\"colour\":\"#3A7BD5\"}]}").tints().get(0);
        assertEquals(Recolour.Mode.COLOURISE, c.mode());
        assertEquals(0x3A7BD5, c.arg());
        final LookFile.Tint h = ok(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":190,\"colour\":\"#3A7BD5\"}]}").tints().get(0);
        assertEquals(190, h.arg());
        assertEquals(0x3A7BD5, h.rgb());
        final LookFile.Tint bare = ok(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":-170}]}").tints().get(0);
        assertEquals(190, bare.degrees(), "read modulo 360 into 0..359");
        assertEquals(LookFile.NO_COLOUR, bare.rgb());
        assertEquals(0, ok(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":360}]}").tints().get(0).degrees());
        assertEquals(0, ok(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":-360}]}").tints().get(0).degrees());
    }

    @Test
    void tintModeRefusals() {
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"tint\",\"colour\":\"#3A7BD5\"}]}")).contains("\"mode\" is one of"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"colourise\"}]}")).contains("\"colour\" is required"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"hue_shift\"}]}")).contains("\"degrees\" is required"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":361}]}")).contains("-360 to 360"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":12.5}]}")).contains("whole number"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":\"90\"}]}")).contains("whole number"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"colour\":\"#808080\",\"degrees\":90}]}")).contains("for mode \"hue_shift\" only"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"mode\":\"colourise\",\"colour\":\"#808080\",\"degrees\":90}]}")).contains("for mode \"hue_shift\" only"));
        // the form check (no definitions) refuses them too
        refused(form(HEAD + "\"tint\":[{\"mode\":\"tint\",\"colour\":\"#3A7BD5\"}]}"));
    }

    @Test
    void refusals() {
        assertTrue(refused(read("{\"format\":9,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]},\"glow\":[{}]}")).contains("format"));
        assertTrue(refused(read("{\"format\":1,\"quale\":\"m:coat\",\"glow\":[{}]}")).contains("\"on\""));
        assertTrue(refused(read("{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"items\":[\"minecraft:stick\"]},\"glow\":[{}]}")).contains("unknown key \"items\""));
        assertTrue(refused(read(HEAD.replace(",\"#minecraft:cows\"", "") + "\"oops\":1,\"glow\":[{}]}")).contains("unknown key \"oops\""));
        assertTrue(refused(read(HEAD + "\"format2\":1}")).contains("unknown key"));
        assertTrue(refused(read("{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]}}")).contains("at least one of"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"colour\":\"C8CCD8\"}]}")).contains("#RRGGBB"));
        assertTrue(refused(read(HEAD + "\"tint\":[{\"colour\":\"#C8CCD\"}]}")).contains("#RRGGBB"));
        assertTrue(refused(read(HEAD + "\"tint\":[{}]}")).contains("\"colour\" is required"));
        assertTrue(refused(read(HEAD + "\"overlays\":[{\"texture\":\"pack:textures/entity/x.png\",\"render\":\"glow\"}]}")).contains("\"render\" is one of"));
        assertTrue(refused(read(HEAD + "\"overlays\":[{\"texture\":\"pack:entity/x\"}]}")).contains(".png"));
        assertTrue(refused(read(HEAD + "\"name\":[{\"text\":\"x\",\"show\":\"never\"}]}")).contains("\"show\" is one of"));
        assertTrue(refused(read(HEAD + "\"particles\":[{\"particle\":\"minecraft:flame\",\"every\":0}]}")).contains("\"every\""));
        assertTrue(refused(read(HEAD + "\"particles\":[{\"particle\":\"minecraft:flame\",\"every\":5,\"on_gain\":true}]}")).contains("unknown key \"on_gain\""));
        assertTrue(refused(read(HEAD + "\"particles\":[{\"particle\":\"minecraft:smoke\",\"every\":5}]}")).contains("no particle"));
        assertTrue(refused(read(HEAD + "\"tint\":[]}")).contains("one or more entries"));
    }

    @Test
    void refusedAgainstTheDefinitions() {
        assertTrue(refused(read(HEAD + "\"glow\":[{\"when\":{\"at_least\":5}}]}")).contains("\"when\""));
        assertTrue(refused(read(HEAD + "\"glow\":[{\"when\":{\"has\":\"golden\"}}]}")).contains("\"when\""));
        assertTrue(refused(read(HEAD.replace("m:coat", "m:none") + "\"glow\":[{}]}")).contains("no quale m:none"));
        assertTrue(refused(read(HEAD.replace("m:coat", "m:edge") + "\"glow\":[{}]}")).contains("does not sit on entities"));
        assertTrue(refused(read("{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"pack:ghost\"]},\"glow\":[{}]}")).contains("no entity type pack:ghost"));
    }

    @Test
    void theOwnNamespacesAreRefused() {
        final DataResult<LookFile> r = LookReader.read(TestQualia.id("minecraft:cow"), JsonParser.parseString(HEAD + "\"glow\":[{}]}"), BIND);
        assertTrue(r.error().isPresent());
    }

    @Test
    void theFormCheckNeedsNoDefinitions() {
        // At a resource reload no definitions exist: an unknown quale, a when no shape checked and an unread particle pass the form.
        assertTrue(form(HEAD.replace("m:coat", "m:later") + "\"glow\":[{\"when\":{\"has\":\"anything\"}}],\"particles\":[{\"particle\":{\"type\":\"pack:spark\",\"x\":1},\"every\":3}]}").result().isPresent());
        // ... and still refuses a bad form.
        refused(form(HEAD + "\"tint\":[{\"colour\":\"red\"}]}"));
        refused(form(HEAD + "\"glow\":[{\"when\":{\"at_least\":1,\"at_most\":2}}]}"));
        refused(form(HEAD + "\"particles\":[{\"particle\":{\"x\":1},\"every\":3}]}"));
    }

    @Test
    void eitherSpellingReadsAndBothTogetherAreRefused() {
        final LookFile.Tint t = ok(HEAD + "\"tint\":[{\"mode\":\"colorize\",\"color\":\"#3A7BD5\"}]}").tints().get(0);
        assertEquals(Recolour.Mode.COLOURISE, t.mode());
        assertEquals(0x3A7BD5, t.arg());
        assertEquals(ok(HEAD + "\"glow\":[{\"colour\":\"#A0B8FF\"}]}").glows(), ok(HEAD + "\"glow\":[{\"color\":\"#A0B8FF\"}]}").glows());
        for (final String part : new String[] {"tint", "glow"}) {
            final String both = HEAD + "\"" + part + "\":[{\"colour\":\"#808080\",\"color\":\"#808080\"}]}";
            assertTrue(refused(read(both)).contains("\"colour\" and \"color\" are two spellings of one key"), part);
            refused(form(both));
        }
    }
}
