package dev.acemagex.qualia.look;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The look plan and the hooks' decisions, with no game (suite/qualia/docs/look-tints.md). */
class LookPlanTest {

    static LookFile file(final String id, final String body) {
        return LookReader.read(TestQualia.id(id), JsonParser.parseString(body), LookReaderTest.BIND).getOrThrow();
    }

    static final ResourceLocation COAT = TestQualia.id("m:coat");
    static final ResourceLocation VIGOUR = TestQualia.id("m:vigour");
    static final int SILVER = 1;
    static final int MOONLIT = 2;

    static QualiaValues values(final Object... pairs) {
        final java.util.Map<ResourceLocation, Integer> m = new java.util.HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((ResourceLocation) pairs[i], (Integer) pairs[i + 1]);
        return QualiaValues.of(m);
    }

    static final LookFile COW = file("pack:a_cow", "{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]},"
            + "\"tint\":[{\"when\":{\"has\":\"silver\"},\"colour\":\"#C8CCD8\"}],"
            + "\"overlays\":[{\"when\":{\"has\":\"moonlit\"},\"texture\":\"pack:textures/entity/a.png\"},{\"texture\":\"pack:textures/entity/b.png\"}],"
            + "\"name\":[{\"when\":{\"has\":\"silver\"},\"text\":\"Silver\"}]}");
    static final LookFile STRONG = file("pack:b_vigour", "{\"format\":1,\"quale\":\"m:vigour\",\"on\":{\"entities\":[\"minecraft:cow\"]},"
            + "\"tint\":[{\"when\":{\"at_least\":50},\"colour\":\"#808080\"}],"
            + "\"overlays\":[{\"texture\":\"pack:textures/entity/c.png\"}],"
            + "\"glow\":[{\"when\":{\"at_least\":95},\"colour\":\"#FFD040\"},{\"colour\":\"#000001\"}],"
            + "\"particles\":[{\"when\":{\"at_least\":80},\"particle\":\"minecraft:flame\",\"every\":40}],"
            + "\"name\":[{\"text\":\"Strong\"}]}");

    @Test
    void nothingStoredNothingApplies() {
        final LookPlan.Plan p = LookPlan.plan(List.of(COW, STRONG), LookReaderTest.SET.lookup(), null);
        assertTrue(p.isEmpty(), p.toString());
    }

    @Test
    void entriesWithAndWithoutWhen() {
        final LookPlan.Plan p = LookPlan.plan(List.of(COW), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertEquals(0xC8CCD8, p.tint());
        // the moonlit overlay does not hold; the one with no when holds because a value is stored
        assertEquals(List.of("pack:textures/entity/b.png"), p.overlays().stream().map(o -> o.texture().toString()).toList());
        assertEquals("Silver", p.name().get().text().getString());
    }

    @Test
    void acrossFilesInIdOrder() {
        final LookPlan.Plan p = LookPlan.plan(List.of(COW, STRONG), LookReaderTest.SET.lookup(), values(COAT, SILVER | MOONLIT, VIGOUR, 96));
        // tints multiply channel by channel
        assertEquals(LookPlan.multiplyRgb(0xC8CCD8, 0x808080), p.tint());
        // overlays: every one, in file then entry order
        assertEquals(List.of("pack:textures/entity/a.png", "pack:textures/entity/b.png", "pack:textures/entity/c.png"),
                p.overlays().stream().map(o -> o.texture().toString()).toList());
        // the first glow and the first name win
        assertEquals(0xFFD040, p.glow().get().rgb().getAsInt());
        assertEquals("Silver", p.name().get().text().getString());
        assertEquals(1, p.particles().size());
    }

    static final ResourceLocation GRADE = TestQualia.id("m:grade");

    static LookFile sheep(final String id, final String fleeces) {
        return file(id, LookReaderTest.SHEEP + "\"fleece\":[" + fleeces + "]}");
    }

    static String fleece(final List<LookFile> files, final QualiaValues values) {
        final LookFile.Fleece f = LookPlan.fleece(files, LookReaderTest.SET.lookup(), values);
        return f == null ? null : f.texture().map(ResourceLocation::getPath).orElse("the game's") + (f.colour().equals(FleeceColour.SAME) ? "" : " " + f.colour().lighter()) + (f.thicker() > 0 ? " +" + f.thicker() : "");
    }

    @Test
    void theFleeceOfEachGrade() {
        final List<LookFile> files = List.of(COW, sheep("pack:sheep", "{\"when\":{\"exactly\":\"poor\"},\"texture\":\"pack:poor.png\"},{\"when\":{\"exactly\":\"fine\"},\"texture\":\"pack:fine.png\"}"));
        assertEquals("poor.png", fleece(files, values(GRADE, 1)));
        assertEquals("fine.png", fleece(files, values(GRADE, 3)));
        // plain, stored or not, has no entry: the game's own wool
        org.junit.jupiter.api.Assertions.assertNull(fleece(files, values(GRADE, 2)));
        org.junit.jupiter.api.Assertions.assertNull(fleece(files, null));
        // another quale's value is none of its business
        org.junit.jupiter.api.Assertions.assertNull(fleece(files, values(COAT, SILVER)));
    }

    @Test
    void theColourComesWithItsEntry() {
        final List<LookFile> files = List.of(sheep("pack:sheep", "{\"when\":{\"exactly\":\"poor\"},\"colourise\":{\"lighter\":-5}},{\"when\":{\"exactly\":\"fine\"},\"colourise\":{\"lighter\":5},\"thicker\":1}"));
        assertEquals("the game's -5.0", fleece(files, values(GRADE, 1)));
        org.junit.jupiter.api.Assertions.assertNull(fleece(files, values(GRADE, 2)));
        assertEquals("the game's 5.0 +1.0", fleece(files, values(GRADE, 3)));
    }

    @Test
    void theThicknessComesWithItsEntry() {
        final List<LookFile> files = List.of(sheep("pack:sheep", "{\"when\":{\"exactly\":\"poor\"},\"texture\":\"pack:poor.png\"},{\"when\":{\"exactly\":\"fine\"},\"texture\":\"pack:fine.png\",\"thicker\":1.5}"));
        assertEquals("poor.png", fleece(files, values(GRADE, 1)));
        assertEquals("fine.png +1.5", fleece(files, values(GRADE, 3)));
    }

    @Test
    void theFirstFleeceThatHoldsWinsAcrossFiles() {
        final LookFile a = sheep("pack:a", "{\"when\":{\"exactly\":\"fine\"},\"texture\":\"pack:a_fine.png\"}");
        final LookFile b = sheep("pack:b", "{\"when\":{\"at_least\":\"plain\"},\"texture\":\"pack:b_good.png\"},{\"texture\":\"pack:b_any.png\"}");
        assertEquals("a_fine.png", fleece(List.of(a, b), values(GRADE, 3)));
        assertEquals("b_good.png", fleece(List.of(b, a), values(GRADE, 3)));
        // with no "when", an entry holds while a value is stored
        assertEquals("b_any.png", fleece(List.of(a, b), values(GRADE, 1)));
    }

    @Test
    void theGlowEntryThatHoldsFirst() {
        final LookPlan.Plan p = LookPlan.plan(List.of(STRONG), LookReaderTest.SET.lookup(), values(VIGOUR, 60));
        assertEquals(1, p.glow().get().rgb().getAsInt());
        assertTrue(p.particles().isEmpty());
    }

    @Test
    void theGlowSnapshot() {
        // entities as {id, values}; STRONG names cows; COW has no glow list
        final LookFile coatGlow = file("pack:a0_coat_glow", "{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]},\"glow\":[{\"when\":{\"has\":\"moonlit\"},\"colour\":\"#A0B8FF\"}]}");
        final List<LookFile> files = List.of(coatGlow, COW, STRONG);
        final record Mob(int id, QualiaValues values) {
        }
        final List<Mob> mobs = List.of(new Mob(1, values(VIGOUR, 96)), new Mob(2, values(VIGOUR, 60)), new Mob(3, null),
                new Mob(4, values(COAT, MOONLIT, VIGOUR, 96)), new Mob(5, values(COAT, SILVER)));
        final Map<Integer, Integer> snap = LookPlan.glowSnapshot(mobs, Mob::id, m -> files, Mob::values, LookReaderTest.SET.lookup());
        // 1: the gold entry; 2: the colourless entry below it holds; 3: nothing stored, nothing; 4: the first file's glow wins; 5: coat stored, no glow holds
        assertEquals(Map.of(1, 0xFFD040, 2, 1, 4, 0xA0B8FF), snap);
        assertEquals(LookPlan.NO_COLOUR, LookPlan.glow(List.of(file("pack:d", "{\"format\":1,\"quale\":\"m:vigour\",\"on\":{\"entities\":[\"minecraft:cow\"]},\"glow\":[{}]}")),
                LookReaderTest.SET.lookup(), values(VIGOUR, 1)));
        assertEquals(Map.of(), LookPlan.glowSnapshot(mobs, Mob::id, m -> List.of(), Mob::values, LookReaderTest.SET.lookup()));
    }

    @Test
    void colourArithmetic() {
        assertEquals(0xC8CCD8, LookPlan.multiplyRgb(0xFFFFFF, 0xC8CCD8));
        assertEquals(0x000000, LookPlan.multiplyRgb(0x000000, 0xC8CCD8));
        assertEquals(0x404040, LookPlan.multiplyRgb(0x808080, 0x808080));
        // white keeps alpha; the see-through alpha (0x26) is kept
        assertEquals(0xFFC8CCD8, LookPlan.tintArgb(-1, 0xC8CCD8));
        assertEquals(0x26C8CCD8, LookPlan.tintArgb(0x26FFFFFF, 0xC8CCD8));
    }

    @Test
    void theTextureFirstNeverBoth() {
        // suite/qualia/docs/look-tints.md: a multiply asks for a texture; recoloured, the colour route draws nothing
        final LookPlan.Plan p = LookPlan.plan(List.of(COW), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        final ResourceLocation cow = ResourceLocation.parse("minecraft:textures/entity/cow/cow.png");
        assertEquals(RecolourKey.multiply(cow, 0xC8CCD8), p.key(cow));
        assertEquals(null, p.multiply(true), "recoloured: the colour is in the texture, no second tint");
        assertEquals(new LookPlan.Multiply(0xC8CCD8), p.multiply(false), "not recoloured: the colour route");
        assertEquals(null, LookPlan.Plan.EMPTY.key(cow), "nothing holds, no texture asked for");
    }

    static final LookFile MODES = file("pack:c_modes", "{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]},"
            + "\"tint\":[{\"when\":{\"has\":\"silver\"},\"mode\":\"colourise\",\"colour\":\"#3A7BD5\"},"
            + "{\"when\":{\"has\":\"moonlit\"},\"mode\":\"hue_shift\",\"degrees\":190},"
            + "{\"when\":{\"has\":\"moonlit\"},\"colour\":\"#808080\"}]}");
    static final LookFile SHIFT = file("pack:d_shift", "{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"minecraft:cow\"]},"
            + "\"tint\":[{\"mode\":\"hue_shift\",\"degrees\":90,\"colour\":\"#FF0000\"}]}");

    @Test
    void theFirstTextureModeWins() {
        // a texture mode is not a multiply; the first that holds wins, in file then entry order
        final LookPlan.Plan silver = LookPlan.plan(List.of(MODES, SHIFT), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertEquals(LookPlan.NO_TINT, silver.tint());
        assertEquals(new LookPlan.Texture(Recolour.Mode.COLOURISE, 0x3A7BD5, 0x3A7BD5), silver.texture().get());
        assertFalse(silver.isEmpty());
        final LookPlan.Plan moonlit = LookPlan.plan(List.of(MODES, SHIFT), LookReaderTest.SET.lookup(), values(COAT, MOONLIT));
        assertEquals(new LookPlan.Texture(Recolour.Mode.HUE_SHIFT, 190, LookPlan.NO_TINT), moonlit.texture().get(), "no colour: no stand-in");
        assertEquals(0x808080, moonlit.tint(), "the multiply beside it still holds");
        final LookPlan.Plan shiftFirst = LookPlan.plan(List.of(SHIFT, MODES), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertEquals(Recolour.Mode.HUE_SHIFT, shiftFirst.texture().get().mode());
    }

    @Test
    void theMultiplyAndTheStandIn() {
        final LookPlan.Plan silver = LookPlan.plan(List.of(MODES), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertEquals(null, silver.multiply(true), "recoloured, and no multiply entry holds");
        assertEquals(new LookPlan.Multiply(0x3A7BD5), silver.multiply(false), "not recoloured: the stand-in, by the colour route");
        final LookPlan.Plan moonlit = LookPlan.plan(List.of(MODES), LookReaderTest.SET.lookup(), values(COAT, MOONLIT));
        final ResourceLocation cow = ResourceLocation.parse("minecraft:textures/entity/cow/cow.png");
        assertEquals(new RecolourKey(cow, Recolour.Mode.HUE_SHIFT, 190, 0x808080), moonlit.key(cow), "the texture mode and the multiply in one texture");
        assertEquals(null, moonlit.multiply(true), "recoloured: both are in the texture");
        assertEquals(new LookPlan.Multiply(0x808080), moonlit.multiply(false), "a hue_shift with no colour has no stand-in: the multiply alone");
        final LookPlan.Plan both = LookPlan.plan(List.of(SHIFT, COW), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertEquals(new LookPlan.Multiply(LookPlan.multiplyRgb(0xC8CCD8, 0xFF0000)), both.multiply(false), "the multiply and the stand-in multiply together");
        assertEquals(null, both.multiply(true));
    }

    @Test
    void recolouringNeedsTheSwitches() {
        final LookPlan.Plan silver = LookPlan.plan(List.of(MODES), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertTrue(LookPlan.recolours(silver, true, true));
        assertFalse(LookPlan.recolours(silver, false, true), "tint = false covers every mode");
        assertFalse(LookPlan.recolours(silver, true, false), "recolour = false: the colour route only");
        final LookPlan.Plan cow = LookPlan.plan(List.of(COW), LookReaderTest.SET.lookup(), values(COAT, SILVER));
        assertTrue(LookPlan.recolours(cow, true, true), "a multiply alone asks for a texture too (0.7.0)");
        assertFalse(LookPlan.recolours(LookPlan.Plan.EMPTY, true, true), "nothing holds");
    }

    @Test
    void theNameDecision() {
        final LookFile.Name looked = COW.names().get(0);
        final LookFile.Name always = new LookFile.Name(java.util.Optional.empty(), looked.text(), LookFile.Show.ALWAYS);
        assertTrue(LookPlan.nameShows(looked, true, false, true));
        assertFalse(LookPlan.nameShows(looked, true, false, false));
        assertTrue(LookPlan.nameShows(always, true, false, false));
        assertFalse(LookPlan.nameShows(always, false, false, true), "vanilla's checks fail");
        assertFalse(LookPlan.nameShows(always, true, true, true), "a mob a player named keeps its name");
    }

    // ---- TintMarks

    @Test
    void marksOneMob() {
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        m.push(a);
        assertTrue(m.take(a));
        assertFalse(m.take(a));
        assertEquals(0, m.size());
    }

    @Test
    void marksNestedInnerLayerFirst() {
        // A is tinted; a layer of A draws B (also tinted): B's wrap and layer pair above A's mark.
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        final Object b = new Object();
        m.push(a);
        m.push(b);
        assertTrue(m.take(b));
        assertTrue(m.take(a), "A's mark survives B's draw");
    }

    @Test
    void marksNestedOuterLayerFirst() {
        // Qualia's layer for A runs before the layer that draws B.
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        final Object b = new Object();
        m.push(a);
        assertTrue(m.take(a));
        m.push(b);
        assertTrue(m.take(b));
    }

    @Test
    void marksAnUntintedInnerMobLeavesTheOuterMark() {
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        final Object b = new Object();
        m.push(a);
        assertFalse(m.take(b), "B was not marked");
        assertTrue(m.take(a));
    }

    @Test
    void marksAnUnpairedPushBelowAMatch() {
        // C's render call pushed but its layers never ran (a spectator); then A pairs above it.
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        final Object c = new Object();
        m.push(c);
        m.push(a);
        assertTrue(m.take(a));
        assertEquals(1, m.size());
        m.clear();
        assertEquals(0, m.size());
    }

    @Test
    void marksAnUnpairedPushAboveAMatchIsTaken() {
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        final Object c = new Object();
        m.push(a);
        m.push(c);
        assertTrue(m.take(a));
        assertEquals(0, m.size(), "the stale mark above A went with it");
    }

    @Test
    void marksTheShadowPass() {
        // Iris draws A's whole render call twice a frame: each call pairs its own wrap and layer.
        final TintMarks<Object> m = new TintMarks<>();
        final Object a = new Object();
        m.push(a);
        assertTrue(m.take(a));
        m.push(a);
        assertTrue(m.take(a));
        assertFalse(m.take(a));
    }

    @Test
    void marksTheCap() {
        final TintMarks<Object> m = new TintMarks<>();
        final Object first = new Object();
        m.push(first);
        for (int i = 1; i < TintMarks.CAP; i++) m.push(new Object());
        assertEquals(TintMarks.CAP, m.size());
        final Object late = new Object();
        m.push(late);
        assertEquals(1, m.size(), "cleared at the cap before the push");
        assertFalse(m.take(first));
        assertTrue(m.take(late));
    }

    // ---- LookIndex

    @Test
    void theIndexMatchesByIdAndTag() {
        final LookFile tagged = file("pack:c_tagged", "{\"format\":1,\"quale\":\"m:coat\",\"on\":{\"entities\":[\"#pack:herd\"]},\"glow\":[{}]}");
        final LookIndex<String> index = new LookIndex<>(List.of(tagged, STRONG, COW), Map.of(), s -> ResourceLocation.parse(s),
                (s, tag) -> tag.toString().equals("pack:herd") && s.equals("minecraft:sheep"));
        assertEquals(List.of(COW, STRONG), index.forType("minecraft:cow"));
        assertEquals(List.of(tagged), index.forType("minecraft:sheep"));
        assertTrue(index.forType("minecraft:pig").isEmpty());
        assertTrue(index.forType(null).isEmpty());
        assertTrue(LookIndex.<String>empty().forType("minecraft:cow").isEmpty());
    }
}
