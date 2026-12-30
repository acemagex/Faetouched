package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.cantrip.TestEnv;
import java.util.List;
import java.util.SortedMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** What the loader refuses and what it reports for the files 0.2.0 added (the contract's 2.9, "What the loader checks", and
 *  2.10): each rule with a control that reads clean. */
class StaffDataTest {

    /** The slice with these files (kind, id, json) added or replaced, read. Single quotes stand for double. */
    private static DataReader.Result with(final String... kindIdJson) {
        final SortedMap<String, SortedMap<ResourceLocation, JsonElement>> files = TestEnv.sliceFiles();
        for (int i = 0; i < kindIdJson.length; i += 3) TestEnv.put(files, kindIdJson[i], kindIdJson[i + 1], kindIdJson[i + 2].replace('\'', '"'));
        return DataReader.read(files, TestEnv.env());
    }

    private static void refused(final String why, final String... kindIdJson) {
        final DataReader.Result r = with(kindIdJson);
        final String head = "refused " + kindIdJson[kindIdJson.length - 3] + " " + kindIdJson[kindIdJson.length - 2] + ": ";
        assertTrue(r.log().stream().anyMatch(l -> l.startsWith(head) && l.contains(why)), "wanted \"" + head + "... " + why + "\" in " + r.log());
    }

    private static void clean(final String... kindIdJson) {
        final DataReader.Result r = with(kindIdJson);
        assertEquals(List.of(), r.log());
        assertEquals(List.of(), r.reports());
    }

    private static void reported(final String what, final String... kindIdJson) {
        final DataReader.Result r = with(kindIdJson);
        assertEquals(List.of(), r.log(), "a report refuses nothing");
        assertEquals(List.of(what), r.reports());
    }

    private static final String EFFECT = "{'format':1,'items':['minecraft:stick'],'effect':'cantrip_test:";

    private static String result(final String effect, final String piece) {
        return EFFECT + effect + "','do':[" + piece + "]}";
    }

    private static String source(final String effect, final String rest) {
        return EFFECT + effect + "'," + rest + "}";
    }

    // ---- refusals ----

    @Test
    void aRefusedDuplicateHoldsNothingAgainstAThirdFile() {
        final String log = "{'format':1,'logs':['minecraft:";
        final DataReader.Result woods = with("wood", "cantrip_test:xa", log + "cherry_log']}", "wood", "cantrip_test:xb", log + "spruce_log','minecraft:cherry_log']}",
                "wood", "cantrip_test:xc", log + "spruce_log']}");
        assertEquals(List.of("refused wood cantrip_test:xb: duplicate: a wood of the log minecraft:cherry_log is also in cantrip_test:xa (the lower ID is kept)"), woods.log());
        final String tail = ",'colour':'#000000'}";
        final DataReader.Result gems = with("gem", "cantrip_test:xa", "{'format':1,'raw':['minecraft:coal'],'cut':'minecraft:charcoal'" + tail,
                "gem", "cantrip_test:xb", "{'format':1,'raw':['minecraft:bone'],'cut':'minecraft:charcoal'" + tail,
                "gem", "cantrip_test:xc", "{'format':1,'raw':['minecraft:bone'],'cut':'minecraft:paper'" + tail);
        assertEquals(1, gems.log().size(), gems.log().toString());
        assertTrue(gems.definitions().gems().containsKey(ResourceLocation.parse("cantrip_test:xc")));
    }

    @Test
    void aFileAboutToGoKnocksNoGoodOneOut() {
        // A refused tag takes its element, and the element the lower wood, two rounds on; the higher wood of the same log stays.
        final DataReader.Result r = with("tag", "cantrip_test:gone", "{'format':1,'kind':'nonsense'}",
                "element", "cantrip_test:gone", "{'format':1,'damage_type':'cantrip_test:gone','colour':'#000000','default_resistance':0}",
                "wood", "cantrip_test:xa", "{'format':1,'logs':['minecraft:cherry_log'],'resistances':{'cantrip_test:gone':5}}",
                "wood", "cantrip_test:xb", "{'format':1,'logs':['minecraft:cherry_log']}");
        assertTrue(r.definitions().woods().containsKey(ResourceLocation.parse("cantrip_test:xb")), r.log().toString());
        assertEquals(3, r.log().size(), r.log().toString());
    }

    @Test
    void aCurioNamesAnEffectThatIsThere() {
        refused("names named effect cantrip_test:nothing, and there is no such file", "curio_source", "cantrip_test:o9", source("nothing", "'on':'hit','cooldown':5"));
        refused("names named effect cantrip_test:nothing, and there is no such file", "curio_result", "cantrip_test:r9", result("nothing", "{'piece':'ward'}"));
        // and a refused effect takes its curios with it
        final DataReader.Result r = with("named_effect", "cantrip_test:chain", "{'format':1,'deliver':{'piece':'chain','targets':0},'results':'on_hit'}");
        for (final String c : List.of("curio_source cantrip_test:o1", "curio_source cantrip_test:o2", "curio_result cantrip_test:r1", "curio_result cantrip_test:r2")) {
            assertTrue(r.log().stream().anyMatch(l -> l.startsWith("refused " + c + ": names named effect cantrip_test:chain")), c);
        }
        assertEquals(5, r.log().size());
    }

    @Test
    void aPartWithNoSpellNamesItsElementAndItsAmount() {
        final String why = "has no spell to take them from";
        refused(why, "curio_result", "cantrip_test:r9", result("chain", "{'piece':'damage','element':'cantrip:fire'}"));
        refused(why, "curio_result", "cantrip_test:r9", result("chain", "{'piece':'damage','amount':3}"));
        refused(why, "curio_result", "cantrip_test:r9", result("chain", "{'piece':'burst','on_hit':[{'piece':'damage'}]}"));
        refused("its heal names its", "curio_result", "cantrip_test:r9", result("chain", "{'piece':'heal'}"));
        refused(why, "named_effect", "cantrip_test:e9", "{'format':1,'deliver':{'piece':'chain','on_hit':[{'piece':'damage'}]},'results':'on_hit'}");
        refused(why, "enchantment", "cantrip_test:n9", "{'format':1,'break_effect':[{'piece':'damage','element':'cantrip:fire'}]}");
        clean("curio_result", "cantrip_test:r9", result("chain", "{'piece':'heal','amount':1}"),
                "enchantment", "cantrip_test:n9", "{'format':1,'break_effect':[{'piece':'damage','element':'cantrip:fire','amount':1}]}");
    }

    @Test
    void whatMayNotStandInAPulseMayNotBeAPulsingEffectsResult() {
        final String summon = "{'piece':'summon','entity':'minecraft:wolf'}";
        refused("may not run inside a pulse", "curio_result", "cantrip_test:r9", result("linger", summon));
        clean("curio_result", "cantrip_test:r9", result("chain", summon));
        refused("may not run inside a pulse", "named_effect", "cantrip_test:mire", "{'format':1,'deliver':{'piece':'pool','radius':2,'duration':80,'pulse':20},'results':'each_pulse'}",
                "curio_result", "cantrip_test:r9", result("mire", summon));
    }

    @Test
    void aNamedEffectIsOneDeliveryWithAnOpenListForItsResults() {
        refused("is a delivery", "named_effect", "cantrip_test:e9", "{'format':1,'deliver':{'piece':'ward'},'results':'on_hit'}");
        refused("has no open child list \"each_pulse\" (open: on_hit)", "named_effect", "cantrip_test:e9", "{'format':1,'deliver':{'piece':'chain'},'results':'each_pulse'}");
        refused("has no open child list \"on_end\" (open: each_pulse)", "named_effect", "cantrip_test:e9", "{'format':1,'deliver':{'piece':'zone'},'results':'on_end'}");
        refused("has no open child list", "named_effect", "cantrip_test:e9", "{'format':1,'deliver':{'piece':'blink'},'results':'on_hit'}");
    }

    @Test
    void aSourceIsATriggerWithNoActionAndChangesOnlyOpenSettings() {
        refused("unknown key \"do\"", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit','do':[{'piece':'ward'}]"));
        refused("cannot be hit_pre", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit_pre'"));
        refused("setting \"range\" of cantrip:zone at cantrip_test:linger#deliver is not open (open: duration, pulse, radius)", "curio_source", "cantrip_test:o9",
                source("linger", "'on':'hit','settings':{'range':3}"));
        refused("\"targets\" must lie between 1", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit','settings':{'targets':0}"));
        clean("curio_source", "cantrip_test:o9", source("chain", "'on':'cantrip:hit','as':'target','match':{'element':'cantrip:ice'},'cooldown':9,'include_minions':true,'settings':{'targets':2}"));
    }

    @Test
    void aMatchsNewFieldsAreChecked() {
        refused("names status cantrip_test:nothing", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit','match':{'target_status':['cantrip_test:chill','cantrip_test:nothing']}"));
        refused("names at least one status", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit','match':{'target_status':[]}"));
        refused("no stat cantrip:size", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit','match':{'has_stat':'size'}"));
        refused("cannot be lost on summon_lost (its reasons: killed, expired, dismissed)", "curio_source", "cantrip_test:o9", source("chain", "'on':'summon_lost','match':{'reason':'lost'}"));
        refused("an event with no reason", "curio_source", "cantrip_test:o9", source("chain", "'on':'hit','match':{'reason':'killed'}"));
    }

    @Test
    void aHoldNamesItsGroupAndAGroupsClarityBlocksIt() {
        refused("names no control group", "status", "cantrip_test:st", "{'format':1,'duration':20,'controls':['root']}");
        refused("names no control group", "status", "cantrip_test:st", "{'format':1,'duration':20,'boon':{'controls':['silence']}}");
        refused("names control group cantrip_test:g, and there is no such file", "status", "cantrip_test:st", "{'format':1,'duration':20,'groups':['cantrip_test:g']}");
        refused("does not block it", "control_group", "cantrip_test:g", "{'format':1,'clarity':'cantrip_test:chill'}");
        final String blocks = "'controls':[{'blocks':'cantrip_test:g'}]";
        refused("is permanent", "status", "cantrip_test:cl", "{'format':1,'duration':'permanent'," + blocks + "}", "control_group", "cantrip_test:g", "{'format':1,'clarity':'cantrip_test:cl'}");
        refused("is itself in a control group", "status", "cantrip_test:cl", "{'format':1,'duration':20,'groups':['cantrip:silence']," + blocks + "}",
                "control_group", "cantrip_test:g", "{'format':1,'clarity':'cantrip_test:cl'}");
        refused("holds \"silence\", \"root\"", "status", "cantrip_test:st", "{'format':1,'duration':20,'controls':[{'floor':1,'blocks':'cantrip:silence'}]}");
        clean("status", "cantrip_test:cl", "{'format':1,'duration':20," + blocks + "}", "control_group", "cantrip_test:g", "{'format':1,'clarity':'cantrip_test:cl'}",
                "status", "cantrip_test:st", "{'format':1,'duration':20,'controls':['root'],'groups':['cantrip_test:g']}");
    }

    @Test
    void whoIsOneOfThreeWordsOrAListOfRelations() {
        final String head = "{'format':1,'tags':[],'recharge':'cantrip_test:heavy','cast':{'piece':'burst','who':";
        for (final String bad : List.of("'friends'", "[]", "['self','self']", "['allies']", "3")) refused("\"who\" must be \"all\"", "spell", "cantrip_test:sw", head + bad + "}}");
        for (final String good : List.of("'all'", "'allies'", "'enemies'", "['self','ally']", "['enemy']")) clean("spell", "cantrip_test:sw", head + good + "}}");
    }

    // ---- reports ----

    @Test
    void aSecondDamagingResultIsReportedAndLetStand() {
        reported("curio_result cantrip_test:r9: a second result of cantrip_test:chain that deals damage, beside cantrip_test:r1 (each named effect has one; its others do something else)",
                "curio_result", "cantrip_test:r9", result("chain", "{'piece':'burst','radius':1,'on_hit':[{'piece':'damage','element':'cantrip:ice','amount':1}]}"));
    }

    @Test
    void aResultThatBringsAboutItsSourcesConditionIsReported() {
        reported("curio_result cantrip_test:r9: it applies cantrip_test:chill, which the source cantrip_test:o1 of the same effect waits for (a result never brings about its own source's condition)",
                "curio_result", "cantrip_test:r9", result("chain", "{'piece':'status','status':'cantrip_test:chill'}"));
        clean("curio_result", "cantrip_test:r9", result("linger", "{'piece':'status','status':'cantrip_test:chill'}"));
        final String tail = ", which the source cantrip_test:o9 of the same effect waits for (a result never brings about its own source's condition)";
        reported("curio_result cantrip_test:r9: it gives a ward" + tail, "curio_source", "cantrip_test:o9", source("chain", "'on':'ward_lost','cooldown':5"),
                "curio_result", "cantrip_test:r9", result("chain", "{'piece':'ward'}"));
        reported("curio_result cantrip_test:r9: it heals" + tail, "curio_source", "cantrip_test:o9", source("chain", "'on':'healed','cooldown':5"),
                "curio_result", "cantrip_test:r9", result("chain", "{'piece':'heal','amount':1}"));
        reported("curio_result cantrip_test:r2: it applies cantrip_test:cut_l" + tail, "curio_source", "cantrip_test:o9", source("chain", "'on':'status_applied','cooldown':5"));
    }

    @Test
    void anEffectWithNoSourceOrNoResultIsReported() {
        final DataReader.Result r = with("named_effect", "cantrip_test:lonely", "{'format':1,'deliver':{'piece':'chain'},'results':'on_hit'}");
        assertEquals(List.of("named_effect cantrip_test:lonely: no curio source makes it, so its results do nothing",
                "named_effect cantrip_test:lonely: no curio result adds to it, so its sources do nothing"), r.reports());
    }

    @Test
    void aSourceWithNeitherLimitIsReported() {
        reported("curio_source cantrip_test:o9: neither \"once_per_cast\" nor a \"cooldown\", so it fires on every creature a cast reaches",
                "curio_source", "cantrip_test:o9", source("chain", "'on':'hit'"));
        clean("curio_source", "cantrip_test:o9", source("chain", "'on':'hit','once_per_cast':true"));
        clean("curio_source", "cantrip_test:o9", source("chain", "'on':'hit','cooldown':1"));
    }

    @Test
    void aPermanentHoldAndAStoppingSlownessAreReported() {
        final String hold = "{'format':1,'duration':'permanent','controls':['root'],'groups':['cantrip:immobilize']}";
        final String tail = ": applies cantrip_test:stone, a permanent hold: it never ends, so no clarity follows";
        clean("status", "cantrip_test:stone", hold);
        reported("spell cantrip_test:sx" + tail, "status", "cantrip_test:stone", hold, "spell", "cantrip_test:sx",
                "{'format':1,'tags':[],'recharge':'cantrip_test:heavy','cast':{'piece':'burst','on_hit':[{'piece':'status','status':'cantrip_test:stone'}]}}");
        reported("pair cantrip_test:px" + tail, "status", "cantrip_test:stone", hold, "pair", "cantrip_test:px",
                "{'format':1,'spell':'cantrip_test:s2','glyph':'cantrip_test:l1','add_children':{'on_hit':[{'piece':'status','status':'cantrip_test:stone'}]}}");
        reported("curio_result cantrip_test:rx" + tail, "status", "cantrip_test:stone", hold, "curio_result", "cantrip_test:rx",
                result("chain", "{'piece':'status','status':'cantrip_test:stone'}"));
        final String slow = "{'format':1,'duration':20,'mob_effects':[{'effect':'minecraft:slowness','amplifier':";
        reported("status cantrip_test:st: Slowness at amplifier 6 or more stops its bearer, and it names no control group, so no clarity follows",
                "status", "cantrip_test:st", slow + "6}]}");
        clean("status", "cantrip_test:st", slow + "5}]}");
        clean("status", "cantrip_test:st", slow + "6}],'groups':['cantrip:immobilize']}");
    }

    @Test
    void aFileInAnOldFolderIsReportedOnceAndNotRead() {
        final DataReader.Result r = with("gem_effect", "cantrip_test:g1_s1", "{'format':1}", "gem_effect", "cantrip_test:g2_s1", "{'nonsense':1}", "trinket", "cantrip_test:t1", "{}");
        assertEquals(List.of(), r.log());
        assertEquals(List.of(
                "gem_effect/ is now pair/ (a glyph's design for a spell; the gem is the spell now): 2 file(s) there not read, the first cantrip_test:g1_s1",
                "trinket/ is now curio_source/ and curio_result/ (joined through a named_effect/): 1 file(s) there not read, the first cantrip_test:t1"), r.reports());
    }
}
