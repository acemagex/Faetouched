package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.engine.Model;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The reader's three passes, every refusal rule, the fixed point, and the vertical slice read whole. */
class DataReaderTest {

    private static ResourceLocation rl(final String s) {
        return ResourceLocation.parse(s);
    }

    /** The slice with one file added or replaced, read. */
    private static DataReader.Result slicePlus(final String kind, final String id, final String json) {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files = TestEnv.sliceFiles();
        TestEnv.put(files, kind, id, json);
        return DataReader.read(files, TestEnv.env());
    }

    private static String refusal(final DataReader.Result r, final String start) {
        for (final String line : r.log()) {
            if (line.startsWith(start)) {
                return line;
            }
        }
        throw new AssertionError("no log line starting with \"" + start + "\" in " + r.log());
    }

    // ---- the slice ----

    @Test
    void theSliceLoadsWholeWithNothingRefused() {
        final DataReader.Result r = TestEnv.slice();
        assertEquals(List.of(), r.log());
        final Definitions d = r.definitions();
        assertEquals(List.of(), d.refused());
        assertEquals(8, d.elements().size());
        assertEquals(List.of(), r.reports(), "the slice keeps every writing rule the loader can see");
        assertEquals("{elements=8, tags=31, spells=9, gems=5, glyphs=6, pairs=17, statuses=9, control groups=2, recharge profiles=2, frames=2, woods=2, "
                + "enchantments=3, named effects=2, curio sources=3, curio results=4, kinds=3, types=4, species=4, resistance displays=1, break displays=0}", d.counts().toString());
        assertEquals(List.of(rl("cantrip_test:s5"), rl("cantrip_test:s6")), d.cuts(rl("cantrip_test:j5")), "a gem type's cuts are the spells that name it");
    }

    @Test
    void theModsOwnDataLoadsAlone() {
        final DataReader.Result r = DataReader.read(TestEnv.modFiles(), TestEnv.env());
        assertEquals(List.of(), r.log());
        assertEquals(8, r.definitions().elements().size());
        assertEquals(16, r.definitions().tags().size());
        assertEquals(List.of(rl("cantrip:immobilize"), rl("cantrip:silence")), List.copyOf(r.definitions().controlGroups().keySet()));
        assertEquals(List.of(), r.reports());
        assertEquals(0, r.definitions().elements().get(rl("cantrip:poison")).defaultResistance());
    }

    @Test
    void poisonHurtsEverythingUnlessAKindOptsOut() {
        // The author, 2026-12-12: "Poison for us should poison everything unless their kind opts out." So no override:
        // Poison's default is 0, and the slice's K2 and K3 opt out with a resistance of 100 of their own.
        final Definitions d = TestEnv.slice().definitions();
        assertEquals(0, d.elements().get(rl("cantrip:poison")).defaultResistance());
        assertEquals(100, d.kinds().get(rl("cantrip_test:k2")).immunities().get(rl("cantrip:poison")));
        assertEquals(100, d.kinds().get(rl("cantrip_test:k3")).immunities().get(rl("cantrip:poison")));
        assertEquals(0, d.elements().get(rl("cantrip:fire")).defaultResistance());
        assertEquals(0xE8743A, d.elements().get(rl("cantrip:fire")).colour());
        assertEquals(rl("cantrip:poison"), d.elements().get(rl("cantrip:poison")).damageType());
    }

    @Test
    void anElementWhoseDamageTypeIsNotThereIsRefused() {
        final String el = "{\"format\":1,\"damage_type\":\"cantrip_test:no_such\",\"colour\":\"#000000\",\"default_resistance\":0}";
        final var files = TestEnv.sliceFiles();
        TestEnv.put(files, "tag", "cantrip_test:wind", "{\"format\":1,\"kind\":\"element\"}");
        TestEnv.put(files, "element", "cantrip_test:wind", el);
        final DataReader.Result r = DataReader.read(files, TestEnv.env());
        assertTrue(refusal(r, "refused element cantrip_test:wind: ").contains("no damage type cantrip_test:no_such"));
    }

    @Test
    void theDefinitionsCarryTheGenerationTheEnvironmentGave() {
        assertEquals(7, DataReader.read(TestEnv.sliceFiles(), TestEnv.env(7)).definitions().generation());
    }

    @Test
    void aPieceCallsPathsAreItsPlaceInTheTree() {
        final Definitions d = TestEnv.slice().definitions();
        final Model.PieceCall cast = d.spells().get(rl("cantrip_test:s3")).cast();
        assertEquals("cast", cast.path());
        assertEquals(rl("cantrip:burst"), cast.piece());
        assertEquals("cast/on_hit/0", cast.children("on_hit").get(0).path());
        assertEquals("cast/on_hit/1", cast.children("on_hit").get(1).path());
        assertEquals(rl("cantrip:status"), cast.children("on_hit").get(1).piece());
        // a zone's pulse list, and a trigger's actions
        assertEquals("cast/each_pulse/0", d.spells().get(rl("cantrip_test:s4")).cast().children("each_pulse").get(0).path());
        final Model.Trigger l3 = d.pairs().get(rl("cantrip_test:l3_s2")).triggers().get(0);
        assertEquals("cantrip_test:l3_s2#triggers/0", l3.key());
        assertEquals("trigger/0/do/0", l3.actions().get(0).path());
        final Model.Trigger l3s5 = d.pairs().get(rl("cantrip_test:l3_s5")).triggers().get(0);
        assertEquals("trigger/0/do/0/on_hit/0", l3s5.actions().get(0).children("on_hit").get(0).path());
        // a status's pulse, a curio result's own place and a source's trigger key
        assertEquals("pulse/do/0", d.statuses().get(rl("cantrip_test:burning")).pulse().get().actions().get(0).path());
        assertEquals("cantrip_test:r1#do/0", d.curioResults().get(rl("cantrip_test:r1")).actions().get(0).path());
        assertEquals("cantrip_test:o1#", d.curioSources().get(rl("cantrip_test:o1")).trigger().key());
    }

    @Test
    void aDesignsSettingsAndAddedChildrenAreStoredByPath() {
        final Definitions d = TestEnv.slice().definitions();
        final Defs.Pair l1 = d.pairs().get(rl("cantrip_test:l1_s1"));
        assertEquals(8, l1.pieceSettings().get("cast").get("spread").getAsInt());
        assertEquals(2.0, ((Amount.Const) l1.stats().get(rl("cantrip:num_projectiles")).flat()).value());
        final Defs.Pair l5 = d.pairs().get(rl("cantrip_test:l5_s1"));
        final List<Model.PieceCall> added = l5.addChildren().get("cast|on_hit");
        assertEquals(1, added.size());
        assertEquals("cast/on_hit/1", added.get(0).path());
        assertEquals("cast/each_pulse/1", d.pairs().get(rl("cantrip_test:l5_s4")).addChildren().get("cast|each_pulse").get(0).path());
        final Defs.Pair l6 = d.pairs().get(rl("cantrip_test:l6_s3"));
        assertEquals(60, l6.pieceSettings().get("cast/on_hit/1").get("extra_duration").getAsInt());
        final Defs.Pair l2 = d.pairs().get(rl("cantrip_test:l2_s1"));
        assertEquals(List.of(rl("cantrip:ice")), l2.addTags());
        assertEquals(List.of(rl("cantrip:ice")), l2.addDamageTypes());
        assertEquals(d.pairs().get(rl("cantrip_test:l4_s2")), d.design(rl("cantrip_test:s2"), rl("cantrip_test:l4")).get());
    }

    @Test
    void theSlicesSpellsHoldTheirStatsTagsAndProfiles() {
        final Defs.Spell s1 = TestEnv.slice().definitions().spells().get(rl("cantrip_test:s1"));
        assertEquals(List.of(rl("cantrip_test:sorcery"), rl("cantrip:projectile"), rl("cantrip:fire")), s1.tags());
        assertEquals(List.of(rl("cantrip:fire")), s1.damageTypes());
        assertEquals(1, s1.level());
        assertEquals(0, s1.stats().get(rl("cantrip:damage")).compareTo(java.math.BigDecimal.valueOf(6)));
        assertEquals(0, s1.stats().get(rl("cantrip:speed")).compareTo(new java.math.BigDecimal("1.5")));
        assertEquals(0, s1.stats().get(rl("cantrip:recovery")).compareTo(java.math.BigDecimal.TEN));
        assertEquals(rl("cantrip_test:workhorse"), s1.recharge());
        final Defs.Recharge workhorse = TestEnv.slice().definitions().recharges().get(rl("cantrip_test:workhorse"));
        assertEquals(new Defs.TimeAvenue(40, 1, false), workhorse.time().get());
        assertTrue(workhorse.rest().all());
        assertTrue(workhorse.site().all());
        assertTrue(workhorse.items());
        assertFalse(workhorse.triggers());
        assertEquals(Defs.Respawn.KEEP, workhorse.respawn());
        assertTrue(TestEnv.slice().definitions().recharges().get(rl("cantrip_test:heavy")).time().isEmpty());
    }

    @Test
    void anAmountIsAConstantOrAHeddleQuantity() {
        assertInstanceOf(Amount.Const.class, TestEnv.slice().definitions().woods().get(rl("cantrip_test:w1")).bonuses().get(0).percent());
        final DataReader.Result r = slicePlus("status", "cantrip_test:tq", "{\"format\":1,\"duration\":20,\"boon\":{\"bonuses\":[{\"scope\":\"global\","
                + "\"stat\":\"cantrip:damage\",\"percent\":{\"type\":\"test:anything\"}}]}}");
        assertEquals(List.of(), r.log());
        assertInstanceOf(Amount.Rule.class, r.definitions().statuses().get(rl("cantrip_test:tq")).boon().bonuses().get(0).percent());
    }

    // ---- refusals, one rule each ----

    @Test
    void anUnknownKeyRefusesTheFileAndNamesTheKey() {
        final DataReader.Result r = slicePlus("spell", "cantrip_test:s1", "{\"format\":1,\"tags\":[\"cantrip:fire\"],\"recharge\":\"cantrip_test:workhorse\","
                + "\"cast\":{\"piece\":\"cantrip:blink\"},\"colour\":\"red\"}");
        assertTrue(refusal(r, "refused spell cantrip_test:s1: ").contains("unknown key \"colour\""));
        assertFalse(r.definitions().spells().containsKey(rl("cantrip_test:s1")));
        assertEquals(8, r.definitions().spells().size());
    }

    @Test
    void aWrongFormatNumberRefusesTheFile() {
        final DataReader.Result newer = slicePlus("tag", "cantrip_test:blood", "{\"format\":2,\"kind\":\"theme\"}");
        assertTrue(refusal(newer, "refused tag cantrip_test:blood: ").contains("format 2 is newer"));
        final DataReader.Result none = slicePlus("tag", "cantrip_test:blood", "{\"kind\":\"theme\"}");
        assertTrue(refusal(none, "refused tag cantrip_test:blood: ").contains("no \"format\""));
        final DataReader.Result text = slicePlus("tag", "cantrip_test:blood", "{\"format\":\"1\",\"kind\":\"theme\"}");
        assertTrue(refusal(text, "refused tag cantrip_test:blood: ").contains("must be a whole number"));
        assertFalse(newer.definitions().tags().containsKey(rl("cantrip_test:blood")));
    }

    @Test
    void aFileThatIsNotAnObjectIsRefused() {
        final DataReader.Result r = slicePlus("gem", "cantrip_test:j7", "[1, 2]");
        assertEquals("refused gem cantrip_test:j7: a gem file holds one JSON object", refusal(r, "refused gem cantrip_test:j7"));
        assertEquals(5, r.definitions().gems().size());
    }

    @Test
    void aSpellsDamageTypeMustBeAmongItsTags() {
        final DataReader.Result r = slicePlus("spell", "cantrip_test:s1", "{\"format\":1,\"tags\":[\"cantrip:fire\"],\"damage_types\":[\"cantrip:ice\"],"
                + "\"recharge\":\"cantrip_test:workhorse\",\"cast\":{\"piece\":\"cantrip:blink\"}}");
        assertTrue(refusal(r, "refused spell cantrip_test:s1: ").contains("damage type cantrip:ice is not among the spell's tags"));
    }

    @Test
    void aDesignsDamageTypeMustStillBeAmongTheSpellsTagsAfterIt() {
        final DataReader.Result r = slicePlus("pair", "cantrip_test:l2_s1", "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l2\","
                + "\"add_damage_types\":[\"cantrip:ice\"]}");
        assertTrue(refusal(r, "refused pair cantrip_test:l2_s1: ").contains("would not be among the spell's tags"));
    }

    @Test
    void aPairsSettingKeyMustBeOpen() {
        final DataReader.Result r = slicePlus("pair", "cantrip_test:l1_s1", "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l1\","
                + "\"settings\":{\"range\":50}}");
        assertTrue(refusal(r, "refused pair cantrip_test:l1_s1: ").contains("\"range\" of cantrip:bolt at cast is not open"));
        // the control: a key the bolt opens, and a settings value the piece itself refuses
        assertEquals(List.of(), slicePlus("pair", "cantrip_test:l1_s1", "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l1\","
                + "\"settings\":{\"pierce\":2}}").log());
        final DataReader.Result tooMuch = slicePlus("pair", "cantrip_test:l1_s1", "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l1\","
                + "\"settings\":{\"pierce\":99}}");
        assertTrue(refusal(tooMuch, "refused pair cantrip_test:l1_s1: ").contains("pierce"));
    }

    @Test
    void aPairsAddedChildrenMustBeInAListThePieceOpens() {
        final DataReader.Result r = slicePlus("pair", "cantrip_test:l5_s4", "{\"format\":1,\"spell\":\"cantrip_test:s4\",\"glyph\":\"cantrip_test:l5\","
                + "\"add_children\":{\"on_end\":[{\"piece\":\"cantrip:status\",\"status\":\"cantrip_test:chill\"}]}}");
        assertTrue(refusal(r, "refused pair cantrip_test:l5_s4: ").contains("child list \"on_end\" of cantrip:pool at cast is not open"));
        final DataReader.Result noPiece = slicePlus("pair", "cantrip_test:l6_s3", "{\"format\":1,\"spell\":\"cantrip_test:s3\",\"glyph\":\"cantrip_test:l6\","
                + "\"piece_settings\":{\"cast/on_hit/5\":{\"extra_duration\":60}}}");
        assertTrue(refusal(noPiece, "refused pair cantrip_test:l6_s3: ").contains("the spell has no piece at cast/on_hit/5"));
    }

    @Test
    void aStatusPulseMayNotHoldACast() {
        final DataReader.Result r = slicePlus("status", "cantrip_test:burning", "{\"format\":1,\"stacking\":\"stack\",\"max_stacks\":5,\"duration\":60,"
                + "\"pulse\":{\"every\":20,\"do\":[{\"piece\":\"cantrip:cast\",\"spell\":\"cantrip_test:s1\"}]}}");
        assertTrue(refusal(r, "refused status cantrip_test:burning: ").contains("cantrip:cast may not run inside a pulse"));
        assertTrue(refusal(r, "refused status cantrip_test:burning: ").contains("pulse/do/0"));
    }

    @Test
    void aZonesEachPulseMayNotHoldACastAtAnyDepth() {
        for (final String lies : List.of("zone", "pool")) eachPulse("{\"format\":1,\"tags\":[\"cantrip:" + lies + "\"],\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"cantrip:" + lies + "\",\"each_pulse\":");
    }

    private static void eachPulse(final String zone) {
        final DataReader.Result direct = slicePlus("spell", "cantrip_test:s4", zone + "[{\"piece\":\"cantrip:summon\",\"entity\":\"minecraft:wolf\"}]}}");
        assertTrue(refusal(direct, "refused spell cantrip_test:s4: ").contains("cantrip:summon may not run inside a pulse"));
        final DataReader.Result deep = slicePlus("spell", "cantrip_test:s4", zone + "[{\"piece\":\"cantrip:burst\",\"on_hit\":[{\"piece\":\"cantrip:cast\","
                + "\"spell\":\"cantrip_test:s1\"}]}]}}");
        assertTrue(refusal(deep, "refused spell cantrip_test:s4: ").contains("cast/each_pulse/0/on_hit/0"));
        // controls: a zone's on_end is no pulse, and a burst in a pulse is fine
        assertEquals(List.of(), slicePlus("spell", "cantrip_test:s4", zone + "[{\"piece\":\"cantrip:burst\"}],\"on_end\":[{\"piece\":\"cantrip:cast\","
                + "\"spell\":\"cantrip_test:s1\"}]}}").log());
    }

    @Test
    void aHitPreTriggerMayHoldOnlyModifyHit() {
        final String head = "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l1\",\"triggers\":[{\"on\":\"hit_pre\",\"do\":[";
        final DataReader.Result r = slicePlus("pair", "cantrip_test:l1_s1", head + "{\"piece\":\"cantrip:damage\",\"amount\":3}]}]}");
        assertTrue(refusal(r, "refused pair cantrip_test:l1_s1: ").contains("a hit_pre trigger runs only cantrip:modify_hit"));
        assertEquals(List.of(), slicePlus("pair", "cantrip_test:l1_s1", head + "{\"piece\":\"cantrip:modify_hit\",\"percent\":-50}]}]}").log());
        assertEquals(List.of(), slicePlus("pair", "cantrip_test:l1_s1", head + "{\"piece\":\"modify_hit\",\"cancel\":true}]}]}").log());
    }

    @Test
    void aFramesBonusOnATagNeedsASchoolTag() {
        final String head = "{\"format\":1,\"pattern\":\"cantrip_test:p1\",\"bonuses\":[{\"scope\":\"tag\",\"tag\":";
        final String tail = ",\"stat\":\"cantrip:damage\",\"percent\":10}]}";
        final DataReader.Result bad = slicePlus("frame", "cantrip_test:f1", head + "\"cantrip:fire\"" + tail);
        assertTrue(refusal(bad, "refused frame cantrip_test:f1: ").contains("needs a tag of kind school"));
        assertTrue(refusal(slicePlus("frame", "cantrip_test:f1", head.replace("tag\",\"tag\"", "spell\",\"spell\"") + "\"cantrip_test:s1\"" + tail),
                "refused frame cantrip_test:f1: ").contains("global or on a tag"));
        assertEquals(List.of(), slicePlus("frame", "cantrip_test:f1", head + "\"cantrip_test:ritualism\"" + tail).log());
        assertEquals(List.of(), slicePlus("frame", "cantrip_test:f1", "{\"format\":1,\"pattern\":\"cantrip_test:p1\",\"bonuses\":[{\"scope\":\"global\","
                + "\"stat\":\"cantrip:damage\",\"flat\":1}]}").log());
        assertTrue(refusal(slicePlus("frame", "cantrip_test:f1", "{\"format\":1,\"pattern\":\"cantrip_test:p1\",\"sockets\":4}"), "refused frame cantrip_test:f1: ")
                .contains("every staff has four faces"));
    }

    @Test
    void aWoodMayBuffAnyTagAndOneOnASchoolIsReportedNotRefused() {
        final String head = "{\"format\":1,\"logs\":[\"minecraft:spruce_log\"],\"bonuses\":[{\"scope\":\"tag\",\"tag\":";
        final String tail = ",\"stat\":\"cantrip:damage\",\"flat\":1}]}";
        for (final String tag : List.of("cantrip_test:blood", "cantrip:fire", "cantrip:zone")) {
            final DataReader.Result r = slicePlus("wood", "cantrip_test:w3", head + "\"" + tag + "\"" + tail);
            assertEquals(List.of(), r.log());
            assertEquals(List.of(), r.reports(), tag);
        }
        final DataReader.Result school = slicePlus("wood", "cantrip_test:w3", head + "\"cantrip_test:sorcery\"" + tail);
        assertEquals(List.of(), school.log());
        assertEquals(List.of("wood cantrip_test:w3: a bonus on cantrip_test:sorcery, a school (a playstyle is the frame's to buff)"), school.reports());
        assertTrue(refusal(slicePlus("wood", "cantrip_test:w3", head.replace("tag\",\"tag\"", "spell\",\"spell\"") + "\"cantrip_test:s1\"" + tail),
                "refused wood cantrip_test:w3: ").contains("global or on a tag"));
    }

    @Test
    void twoDesignsForOnePairRefuseTheHigherIdAndNameBoth() {
        final String same = "{\"format\":1,\"spell\":\"cantrip_test:s1\",\"glyph\":\"cantrip_test:l1\",\"stats\":{\"damage\":{\"flat\":1}}}";
        final DataReader.Result higher = slicePlus("pair", "cantrip_test:l1_s1_again", same);
        final String line = refusal(higher, "refused pair cantrip_test:l1_s1_again: ");
        assertTrue(line.contains("cantrip_test:l1_s1"), line);
        assertEquals(17, higher.definitions().pairs().size());
        assertTrue(higher.definitions().pairs().containsKey(rl("cantrip_test:l1_s1")));
        // the other way round: the new file's ID is the lower, so it is kept and the slice's own is refused
        final DataReader.Result lower = slicePlus("pair", "cantrip_test:a_l1_s1", same);
        final String other = refusal(lower, "refused pair cantrip_test:l1_s1: ");
        assertTrue(other.contains("cantrip_test:a_l1_s1"), other);
        assertTrue(lower.definitions().pairs().containsKey(rl("cantrip_test:a_l1_s1")));
        assertEquals(1, lower.log().size());
    }

    @Test
    void twoFilesForOneThingAreRefused() {
        final DataReader.Result raw = slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[\"minecraft:stick\",\"minecraft:diamond\"],\"cut\":\"minecraft:coal\",\"colour\":\"#000000\"}");
        assertTrue(refusal(raw, "refused gem cantrip_test:j7: ").contains("a gem whose raw item is minecraft:diamond is also in cantrip_test:j3"));
        final DataReader.Result cut = slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[\"minecraft:stick\"],\"cut\":\"minecraft:echo_shard\",\"colour\":\"#000000\"}");
        assertTrue(refusal(cut, "refused gem cantrip_test:j7: ").contains("a gem whose cut item is minecraft:echo_shard is also in cantrip_test:j3"));
        assertEquals(5, cut.definitions().gems().size());
        final DataReader.Result w = slicePlus("wood", "cantrip_test:w3", "{\"format\":1,\"logs\":[\"minecraft:oak_log\"]}");
        assertTrue(refusal(w, "refused wood cantrip_test:w3: ").contains("a wood of the log minecraft:oak_log is also in cantrip_test:w1"));
    }

    @Test
    void aGemNamesItsRawItemsOrOneTagAndItsItemsMustExist() {
        final String tail = ",\"cut\":\"minecraft:coal\",\"colour\":\"#000000\"}";
        assertTrue(refusal(slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[\"minecraft:stick\",\"#c:gems\"]" + tail), "refused gem cantrip_test:j7: ")
                .contains("item IDs or one item tag, not both"));
        assertTrue(refusal(slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[]" + tail), "refused gem cantrip_test:j7: ").contains("at least one item"));
        assertTrue(refusal(slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[\"other:thing\"]" + tail), "refused gem cantrip_test:j7: ")
                .contains("no item other:thing"));
        assertTrue(refusal(slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[\"minecraft:coal\"]" + tail), "refused gem cantrip_test:j7: ")
                .contains("also a raw item"));
        final DataReader.Result tag = slicePlus("gem", "cantrip_test:j7", "{\"format\":1,\"raw\":[\"#c:gems\"]" + tail);
        assertEquals(List.of(), tag.log());
        assertEquals(rl("c:gems"), tag.definitions().gems().get(rl("cantrip_test:j7")).raw().tag().get());
        assertTrue(refusal(slicePlus("spell", "cantrip_test:s1", "{\"format\":1,\"gem\":\"cantrip_test:j9\",\"tags\":[],\"recharge\":\"cantrip_test:heavy\",\"cast\":{\"piece\":\"blink\"}}"),
                "refused spell cantrip_test:s1: ").contains("names gem cantrip_test:j9, and there is no such file"));
    }

    @Test
    void anElementNeedsATagOfKindElementUnderTheSameId() {
        final String el = "{\"format\":1,\"damage_type\":\"cantrip_test:wind\",\"colour\":\"#AABBCC\",\"default_resistance\":0}";
        assertTrue(refusal(slicePlus("element", "cantrip_test:wind", el), "refused element cantrip_test:wind: ").contains("no tag of kind element under the same ID (an element needs one: "));
        final DataReader.Result wrong = slicePlus("element", "cantrip_test:blood", el);
        assertTrue(refusal(wrong, "refused element cantrip_test:blood: ").contains("is of kind theme"));
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files = TestEnv.sliceFiles();
        TestEnv.put(files, "element", "cantrip_test:wind", el);
        TestEnv.put(files, "tag", "cantrip_test:wind", "{\"format\":1,\"kind\":\"element\"}");
        final DataReader.Result ok = DataReader.read(files, TestEnv.env());
        assertEquals(List.of(), ok.log());
        assertEquals(9, ok.definitions().elements().size());
    }

    @Test
    void aStatNeedsToExistAndABareNameMeansCantrip() {
        final String head = "{\"format\":1,\"tags\":[\"cantrip:fire\"],\"recharge\":\"cantrip_test:workhorse\",\"cast\":{\"piece\":\"cantrip:blink\"},\"stats\":{";
        assertTrue(refusal(slicePlus("spell", "cantrip_test:sx", head + "\"bogus\":1}}"), "refused spell cantrip_test:sx: ").contains("no stat cantrip:bogus"));
        final DataReader.Result ok = slicePlus("spell", "cantrip_test:sx", head + "\"damage\":4,\"cantrip:range\":9}}");
        assertEquals(List.of(), ok.log());
        final Map<ResourceLocation, java.math.BigDecimal> stats = ok.definitions().spells().get(rl("cantrip_test:sx")).stats();
        assertEquals(0, stats.get(rl("cantrip:damage")).compareTo(java.math.BigDecimal.valueOf(4)));
        assertEquals(0, stats.get(rl("cantrip:range")).compareTo(java.math.BigDecimal.valueOf(9)));
    }

    @Test
    void aPieceCallNamesARegisteredPieceAndItsSettingsAreChecked() {
        final String head = "{\"format\":1,\"tags\":[\"cantrip:fire\"],\"recharge\":\"cantrip_test:workhorse\",\"cast\":";
        assertTrue(refusal(slicePlus("spell", "cantrip_test:sx", head + "{\"piece\":\"cantrip:nothing\"}}"), "refused spell cantrip_test:sx: ")
                .contains("cast: no piece cantrip:nothing"));
        assertTrue(refusal(slicePlus("spell", "cantrip_test:sx", head + "{\"piece\":\"cantrip:bolt\",\"on_hit\":[{\"piece\":\"cantrip:damage\"},{\"piece\":\"cantrip:status\","
                + "\"status\":\"cantrip_test:nothing\"}]}}"), "refused spell cantrip_test:sx: ").contains("no status cantrip_test:nothing"));
        final String line = refusal(slicePlus("spell", "cantrip_test:sx", head + "{\"piece\":\"cantrip:bolt\",\"on_hit\":[{\"piece\":\"cantrip:damage\"},"
                + "{\"piece\":\"cantrip:damage\",\"amount\":-1}]}}"), "refused spell cantrip_test:sx: ");
        assertTrue(line.contains("cast/on_hit/1: cantrip:damage"), line);
        assertTrue(refusal(slicePlus("spell", "cantrip_test:sx", head + "{\"piece\":\"cantrip:bolt\",\"speed\":99}}"), "refused spell cantrip_test:sx: ")
                .contains("speed"));
        assertTrue(refusal(slicePlus("spell", "cantrip_test:sx", head + "{\"piece\":\"cantrip:self\",\"do\":[{\"piece\":\"cantrip:ward\",\"amount\":1.9}]}}"),
                "refused spell cantrip_test:sx: ").contains("\"amount\" must be a whole number"), "a part of a ward stops nothing");
    }

    @Test
    void idsNeedTheirNamespaceExceptWhereAKeyNamesAPiece() {
        assertEquals(List.of(), slicePlus("spell", "cantrip_test:sx", "{\"format\":1,\"tags\":[\"cantrip:fire\"],\"recharge\":\"cantrip_test:workhorse\","
                + "\"cast\":{\"piece\":\"blink\"}}").log());
        assertTrue(refusal(slicePlus("spell", "cantrip_test:sx", "{\"format\":1,\"tags\":[\"fire\"],\"recharge\":\"cantrip_test:workhorse\","
                + "\"cast\":{\"piece\":\"blink\"}}"), "refused spell cantrip_test:sx: ").contains("with its namespace"));
    }

    @Test
    void aTriggerReadsItsFiltersAndItsCondition() {
        final DataReader.Result r = slicePlus("status", "cantrip_test:tw", "{\"format\":1,\"duration\":20,\"boon\":{\"triggers\":[{\"on\":\"near\","
                + "\"as\":\"near\"}]}}");
        assertTrue(refusal(r, "refused status cantrip_test:tw: ").contains("must be one of"));
        final DataReader.Result ok = slicePlus("status", "cantrip_test:tw", "{\"format\":1,\"duration\":20,\"boon\":{\"triggers\":[{\"on\":\"hit\","
                + "\"as\":\"near\",\"range\":5,\"cooldown\":30,\"any_spell\":true,\"include_free\":true,\"match\":{\"element\":\"cantrip:fire\",\"by_bearer\":true},"
                + "\"when\":{\"type\":\"test:anything\"},\"do\":[{\"piece\":\"cantrip:ward\"}]}]}}");
        assertEquals(List.of(), ok.log());
        final Model.Trigger t = ok.definitions().statuses().get(rl("cantrip_test:tw")).boon().triggers().get(0);
        assertEquals(Model.EventKind.HIT, t.on());
        assertEquals(Model.As.NEAR, t.as());
        assertEquals(5.0, t.range());
        assertEquals(30, t.cooldown());
        assertTrue(t.anySpell());
        assertEquals(new Model.Include(true, false, false, false), t.include());
        assertEquals(java.util.Optional.of(rl("cantrip:fire")), t.match().element());
        assertEquals(java.util.Optional.of(true), t.match().byBearer());
        assertTrue(t.when().isPresent());
        // a trigger with nothing to do is refused
        assertTrue(refusal(slicePlus("status", "cantrip_test:tw", "{\"format\":1,\"duration\":20,\"boon\":{\"triggers\":[{\"on\":\"hit\",\"do\":[]}]}}"),
                "refused status cantrip_test:tw: ").contains("at least one piece"));
    }

    @Test
    void aStatusReadsItsControlsOnceFromItsOwnListAndItsBoons() {
        final DataReader.Result r = slicePlus("status", "cantrip_test:stun", "{\"format\":1,\"duration\":40,\"controls\":[\"silence\",{\"floor\":3}],\"groups\":[\"cantrip:silence\",\"cantrip:immobilize\"],"
                + "\"boon\":{\"controls\":[\"root\"]},\"show\":{\"on_start\":{\"type\":\"test:anything\"}}}");
        assertEquals(List.of(), r.log());
        final Defs.Status s = r.definitions().statuses().get(rl("cantrip_test:stun"));
        assertTrue(s.controls().silence());
        assertTrue(s.controls().root());
        assertEquals(3, s.controls().floor().getAsInt());
        assertEquals(Model.Controls.NONE, s.boon().controls());
        assertTrue(s.show().start().isPresent());
        assertTrue(s.show().end().isEmpty());
        assertTrue(s.duration().isPresent());
        final DataReader.Result perm = slicePlus("status", "cantrip_test:stun", "{\"format\":1,\"duration\":\"permanent\"}");
        assertTrue(perm.definitions().statuses().get(rl("cantrip_test:stun")).duration().isEmpty());
        assertTrue(refusal(slicePlus("status", "cantrip_test:stun", "{\"format\":1,\"duration\":0}"), "refused status cantrip_test:stun: ").contains("between 1 and"));
        assertTrue(refusal(slicePlus("status", "cantrip_test:stun", "{\"format\":1}"), "refused status cantrip_test:stun: ").contains("no \"duration\""));
        assertTrue(refusal(slicePlus("status", "cantrip_test:stun", "{\"format\":1,\"duration\":5,\"mob_effects\":[{\"effect\":\"other:effect\"}]}"),
                "refused status cantrip_test:stun: ").contains("no mob effect other:effect"));
    }

    @Test
    void aResistanceDisplayNamesAnElementAndAnOutcome() {
        final DataReader.Result r = slicePlus("resistance_display", "cantrip_test:rd", "{\"format\":1,\"element\":\"cantrip:ice\",\"show\":{\"type\":\"test:anything\"}}");
        assertEquals(List.of(), r.log());
        assertEquals(2, r.definitions().resistanceDisplays().size(), "the slice's own is Fire's");
        assertTrue(refusal(slicePlus("resistance_display", "cantrip_test:rd", "{\"format\":1,\"element\":\"cantrip:wind\",\"show\":{\"type\":\"test:anything\"}}"),
                "refused resistance_display cantrip_test:rd: ").contains("no such file"));
    }

    // ---- the fixed point ----

    @Test
    void aRefusedStatusRefusesTheSpellNamingItAndTheDesignsNamingThatSpell() {
        final DataReader.Result r = slicePlus("status", "cantrip_test:chill", "{\"format\":1,\"duration\":100,\"bogus\":true}");
        assertTrue(refusal(r, "refused status cantrip_test:chill: ").contains("unknown key \"bogus\""));
        // round 1: what names the status
        assertEquals("refused spell cantrip_test:s3: names status cantrip_test:chill, which was refused", refusal(r, "refused spell cantrip_test:s3: "));
        assertEquals("refused curio_source cantrip_test:o1: names status cantrip_test:chill, which was refused", refusal(r, "refused curio_source cantrip_test:o1: "));
        assertEquals("refused pair cantrip_test:l5_s4: names status cantrip_test:chill, which was refused", refusal(r, "refused pair cantrip_test:l5_s4: "));
        // l6_s3 re-reads the spell's status piece with its extra duration, so it names the status itself, in round 1
        assertEquals("refused pair cantrip_test:l6_s3: names status cantrip_test:chill, which was refused", refusal(r, "refused pair cantrip_test:l6_s3: "));
        // round 2: what names the spell
        for (final String design : List.of("l1_s3", "l2_s3", "l4_s3")) {
            assertEquals("refused pair cantrip_test:" + design + ": names spell cantrip_test:s3, which was refused",
                    refusal(r, "refused pair cantrip_test:" + design + ": "));
        }
        final Definitions d = r.definitions();
        assertFalse(d.statuses().containsKey(rl("cantrip_test:chill")));
        assertFalse(d.spells().containsKey(rl("cantrip_test:s3")));
        assertFalse(d.pairs().containsKey(rl("cantrip_test:l6_s3")));
        assertEquals(8, d.spells().size());
        assertEquals(9 - 1, d.statuses().size());
        assertEquals(2, d.curioSources().size());
        assertEquals(17 - 5, d.pairs().size());
        assertEquals(r.log().size(), d.refused().size());
        // the rest are untouched: 1 status + 1 spell + S3's 4 pairs + L5 on S4 + O1 = 8 refusals
        assertEquals(8, r.log().size(), r.log().toString());
    }

    @Test
    void aRefusedElementTagRefusesTheElementAndWhatNamesIt() {
        final DataReader.Result r = slicePlus("tag", "cantrip:fire", "{\"format\":1,\"kind\":\"nonsense\"}");
        assertTrue(refusal(r, "refused tag cantrip:fire: ").contains("must be one of"));
        assertEquals("refused element cantrip:fire: names tag cantrip:fire, which was refused", refusal(r, "refused element cantrip:fire: "));
        assertEquals("refused spell cantrip_test:s1: names tag cantrip:fire, which was refused", refusal(r, "refused spell cantrip_test:s1: "));
        assertEquals("refused wood cantrip_test:w1: names tag cantrip:fire, which was refused", refusal(r, "refused wood cantrip_test:w1: "));
        assertFalse(r.definitions().elements().containsKey(rl("cantrip:fire")));
    }

    @Test
    void aFileNamingSomethingThatIsNotThereIsRefusedAtOnce() {
        final DataReader.Result r = slicePlus("pair", "cantrip_test:l1_s1", "{\"format\":1,\"spell\":\"cantrip_test:nothing\",\"glyph\":\"cantrip_test:l1\"}");
        assertTrue(refusal(r, "refused pair cantrip_test:l1_s1: ").contains("names spell cantrip_test:nothing, and there is no such file"));
        assertEquals(1, r.log().size());
    }

    @Test
    void theReaderIsDeterministicAndItsMapsAreSorted() {
        final DataReader.Result a = TestEnv.slice();
        final DataReader.Result b = TestEnv.slice();
        assertEquals(a.definitions().counts(), b.definitions().counts());
        assertEquals(List.copyOf(a.definitions().spells().keySet()), List.copyOf(b.definitions().spells().keySet()));
        assertEquals(rl("cantrip_test:s1"), a.definitions().spells().firstKey());
        assertEquals(rl("cantrip_test:s9"), a.definitions().spells().lastKey());
    }

    @Test
    void aColourReadsInEitherSpellingAndNotInBoth() {
        final String el = "{\"format\":1,\"damage_type\":\"cantrip:fire\",\"color\":\"#102030\",\"default_resistance\":0}";
        final String gem = "{\"format\":1,\"raw\":[\"minecraft:stick\"],\"cut\":\"minecraft:coal\",\"color\":\"#102030\"}";
        final String both = "\"colour\" and \"color\" are two spellings of one key";
        assertEquals(0x102030, slicePlus("gem", "cantrip_test:j7", gem).definitions().gems().get(rl("cantrip_test:j7")).colour());
        assertEquals(0x102030, slicePlus("element", "cantrip:fire", el).definitions().elements().get(rl("cantrip:fire")).colour());
        assertTrue(refusal(slicePlus("gem", "cantrip_test:j7", gem.replace("\"color\"", "\"colour\":\"#000000\",\"color\"")), "refused gem cantrip_test:j7: ").contains(both));
        assertTrue(refusal(slicePlus("element", "cantrip:fire", el.replace("\"color\"", "\"colour\":\"#000000\",\"color\"")), "refused element cantrip:fire: ").contains(both));
    }
}
