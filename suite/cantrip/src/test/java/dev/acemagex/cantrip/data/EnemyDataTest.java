package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.engine.Amount;
import dev.acemagex.cantrip.piece.Behaviours;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The files of the enemy rules (the contract's 2.13): what each is refused for, what is reported, and the deepest weakness. */
class EnemyDataTest {

    private static DataReader.Result with(final String... kindIdJson) {
        final var files = TestEnv.sliceFiles();
        for (int i = 0; i < kindIdJson.length; i += 3) TestEnv.put(files, kindIdJson[i], "cantrip_test:" + kindIdJson[i + 1], kindIdJson[i + 2].replace('\'', '"'));
        return DataReader.read(files, TestEnv.env());
    }

    private static void refused(final String why, final String... kindIdJson) {
        final DataReader.Result r = with(kindIdJson);
        assertEquals(1, r.log().size(), r.log().toString());
        assertTrue(r.log().get(0).contains(why), r.log().get(0));
    }

    private static Definitions clean(final String... kindIdJson) {
        final DataReader.Result r = with(kindIdJson);
        assertEquals(List.of(), r.log());
        return r.definitions();
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("cantrip_test", path);
    }

    private static final String GOLEM = "{'format':1,'entities':['minecraft:iron_golem'],'kind':'cantrip_test:k2'";

    @Test
    void eachNeedsATagOfItsOwnKind() {
        refused("no tag of kind creature_kind", "kind", "k9", "{'format':1}");
        refused("no tag of kind creature_type", "type", "y9", "{'format':1}");
        refused("is of kind creature_kind, and a type needs kind creature_type", "type", "k1", "{'format':1}");
        refused("no tag of kind species", "species", "c9", "{'format':1,'entities':['minecraft:pig'],'kind':'cantrip_test:k1'}");
        refused("must be one of element, school, theme, delivery, creature_kind, creature_type, species, other, not creature", "tag", "t9", "{'format':1,'kind':'creature'}");
    }

    @Test
    void aSpeciesNamesItsKindAndItsEntityTypesOnceEach() {
        refused("no \"kind\"", "species", "c1", "{'format':1,'entities':['minecraft:iron_golem']}");
        refused("there is no such file", "species", "c1", "{'format':1,'entities':['minecraft:iron_golem'],'kind':'cantrip_test:k9'}");
        refused("not a tag (#minecraft:skeletons)", "species", "c1", "{'format':1,'entities':['#minecraft:skeletons'],'kind':'cantrip_test:k2'}");
        refused("at least one entity type", "species", "c1", "{'format':1,'entities':[],'kind':'cantrip_test:k2'}");
        refused("no entity type other:thing", "species", "c1", "{'format':1,'entities':['other:thing'],'kind':'cantrip_test:k2'}");
        refused("duplicate: a species of the entity type minecraft:iron_golem is also in cantrip_test:c1", "tag", "c2", "{'format':1,'kind':'species'}", "species", "c2", GOLEM + "}");
    }

    @Test
    void aSpeciesBehavioursReadInEitherSpellingAndNotInBoth() {
        final DataReader.Result r = with("species", "c1", GOLEM + ",'behaviors':[{'behavior':'other:hops','color':3}]}");
        assertEquals(List.of(), r.log());
        final var b = r.definitions().species().get(id("c1")).behaviours().get(0);
        assertEquals(with("species", "c1", GOLEM + ",'behaviours':[{'behaviour':'other:hops','color':3}]}").definitions().species().get(id("c1")).behaviours().get(0), b);
        assertEquals(TestEnv.json("{'color':3}"), b.read(), "the behaviour's own keys are left as they are, and Cantrip's are not among them");
        refused("\"behaviours\" and \"behaviors\" are two spellings of one key", "species", "c1", GOLEM + ",'behaviors':[],'behaviours':[]}");
        refused("\"behaviour\" and \"behavior\" are two spellings of one key", "species", "c1", GOLEM + ",'behaviours':[{'behaviour':'other:hops','behavior':'other:hops'}]}");
    }

    @Test
    void aSpeciesHoldsItsBreakItsClarityItsResistancesAndItsBehaviours() {
        final DataReader.Result r = with("species", "c1", GOLEM + ",'types':['cantrip_test:y1'],'break':{'share':10,'lockout':0},'clarity':{'cantrip:immobilize':200},"
                + "'statuses':['cantrip_test:chill'],'behaviours':[{'behaviour':'other:hops','height':3}],'resistances':{'cantrip:holy':10,'cantrip:fire':{'type':'test:anything'}}}");
        assertEquals(List.of(), r.log());
        final Defs.Species s = r.definitions().species().get(id("c1"));
        assertEquals(new Defs.BreakRule(OptionalInt.of(10), OptionalInt.empty(), OptionalInt.of(0)), s.breaks());
        assertEquals(200, s.clarity().get(ResourceLocation.parse("cantrip:immobilize")));
        assertEquals(List.of(id("chill")), s.statuses());
        assertEquals(TestEnv.json("{'height':3}"), s.behaviours().get(0).read());
        assertInstanceOf(Amount.Const.class, s.resistances().get(ResourceLocation.parse("cantrip:holy")));
        assertInstanceOf(Amount.Rule.class, s.resistances().get(ResourceLocation.parse("cantrip:fire")));
        assertEquals(List.of(), r.reports());
        refused("must lie between 1 and 100", "species", "c1", GOLEM + ",'break':{'share':0}}");
        refused("must lie between 1 and 100", "species", "c1", GOLEM + ",'break':{'share':101}}");
        refused("unknown key \"decay\"", "species", "c1", GOLEM + ",'break':{'decay':5}}");
        refused("names control group cantrip_test:nothing", "species", "c1", GOLEM + ",'clarity':{'cantrip_test:nothing':5}}");
        refused("whole number", "species", "c1", GOLEM + ",'resistances':{'cantrip:holy':10.5}}");
    }

    @Test
    void aBehaviourHasCantripsKeysAndItsOwn() {
        final DataReader.Result r = with("species", "c1", GOLEM + ",'behaviours':[{'behaviour':'cantrip:turn_aside'},{'behaviour':'cantrip:blink_away','chance':40,'cooldown':60,"
                + "'elements':['cantrip:fire'],'when':{'type':'test:anything'},'show':{'type':'test:anything'},'include_periodic':true,'range':6}]}");
        assertEquals(List.of(), r.log());
        final List<Defs.Behaviour> b = r.definitions().species().get(id("c1")).behaviours();
        assertEquals(new Defs.Behaviour(ResourceLocation.parse("cantrip:turn_aside"), TestEnv.BEHAVIOURS.get(ResourceLocation.parse("cantrip:turn_aside")), new Behaviours.Turning(360, 90),
                100, 0, List.of(), Optional.empty(), false, Optional.empty()), b.get(0), "what is left out");
        assertEquals(new Behaviours.Blinking(6, 3, Optional.empty(), 40), b.get(1).read());
        assertEquals(40, b.get(1).chance());
        assertEquals(60, b.get(1).cooldown());
        assertEquals(List.of(ResourceLocation.parse("cantrip:fire")), b.get(1).elements());
        assertTrue(b.get(1).when().isPresent() && b.get(1).show().isPresent() && b.get(1).periodic());
        final String head = GOLEM + ",'behaviours':[{'behaviour':";
        refused("\"behaviours[0]\": there is no behaviour cantrip:hops (there are cantrip:blink_away, cantrip:turn_aside, other:hops)", "species", "c1", head + "'cantrip:hops'}]}");
        refused("unknown setting \"rnage\" (it reads least, range, tells, tells_for)", "species", "c1", head + "'cantrip:blink_away','rnage':6}]}");
        refused("\"least\" must lie between 1.0 and 6.0", "species", "c1", head + "'cantrip:blink_away','range':6,'least':7}]}");
        refused("\"tells\" must be a word of small letters, digits and underscores", "species", "c1", head + "'cantrip:blink_away','tells':'Jump off'}]}");
        refused("\"tells_for\" must lie between 20.0 and 1200.0", "species", "c1", head + "'cantrip:blink_away','tells':'dodge','tells_for':5}]}");
        refused("\"arc\" must lie between 1.0 and 360.0", "species", "c1", head + "'cantrip:turn_aside','arc':0}]}");
        refused("must lie between 1 and 100", "species", "c1", head + "'cantrip:turn_aside','chance':0}]}");
        refused("element cantrip:nothing", "species", "c1", head + "'cantrip:turn_aside','elements':['cantrip:nothing']}]}");
    }

    @Test
    void aCreaturesReactionsWriteTheirNumbersOut() {
        final String head = "{'format':1,'triggers':[{'on':'died','as':'near','match':{'relation':'ally','broken':true,'same_species':false},'do':[";
        clean("kind", "k1", head + "{'piece':'damage','element':'cantrip:fire','amount':1}]}]}");
        refused("a kind has no spell to take them from", "kind", "k1", head + "{'piece':'damage'}]}]}");
        refused("a type has no spell to take it from", "type", "y4", head + "{'piece':'heal'}]}]}");
        refused("\"triggers[0].match.relation\" must be one of [self, ally, enemy]", "kind", "k1", "{'format':1,'triggers':[{'on':'died','match':{'relation':'friend'},'do':[{'piece':'ward'}]}]}");
        refused("no status cantrip_test:nothing", "kind", "k1", "{'format':1,'triggers':[{'on':'died','do':[{'piece':'remove_status','status':'cantrip_test:nothing'}]}]}");
        refused("names its \"status\"", "kind", "k1", "{'format':1,'triggers':[{'on':'died','do':[{'piece':'remove_status'}]}]}");
    }

    @Test
    void thereIsOneBreakDisplay() {
        final Definitions d = clean("break_display", "a", "{'format':1,'on_break':[]}");
        assertEquals(4, d.breakDisplay().orElseThrow().steps());
        refused("duplicate: a resistance display for cantrip:ice is also in cantrip_test:a", "resistance_display", "a", "{'format':1,'element':'cantrip:ice','show':[]}",
                "resistance_display", "b", "{'format':1,'element':'cantrip:ice','show':[]}");
        refused("duplicate: the pack's one break display is also in cantrip_test:a", "break_display", "a", "{'format':1}", "break_display", "b", "{'format':1,'steps':2}");
    }

    @Test
    void theOldFoldersAreReported() {
        final DataReader.Result r = with("creature", "c1", "{}", "creature_kind", "k1", "{}");
        assertEquals(List.of(), r.log());
        assertEquals(List.of("creature/ is now species/ (the whole answer for its entity types): 1 file(s) there not read, the first cantrip_test:c1",
                "creature_kind/ is now kind/ (one for each creature: its immunities) and type/ (any number: resistances that add): 1 file(s) there not read, the first cantrip_test:k1"), r.reports());
    }

    @Test
    void aSourceThatWaitsForTheWardItsOwnResultGivesIsReported() {
        final DataReader.Result r = with("curio_source", "o9", "{'format':1,'items':['minecraft:stick'],'effect':'cantrip_test:chain','on':'warded','cooldown':5}",
                "curio_result", "r9", "{'format':1,'items':['minecraft:stick'],'effect':'cantrip_test:chain','do':[{'piece':'ward'}]}");
        assertEquals(1, r.reports().stream().filter(l -> l.contains("it gives a ward, which the source cantrip_test:o9")).count(), r.reports().toString());
    }

    @Test
    void theDeepestWeaknessCountsTypesSpeciesAndEveryStatusOnceAndAnImmunityInsteadOfAll() {
        final Definitions slice = TestEnv.slice().definitions();
        final Deepest deepest = Deepest.of(slice).orElseThrow();
        assertEquals(ResourceLocation.parse("cantrip:lightning"), deepest.element());
        assertEquals(-75, deepest.unbroken(), "E2 or E4 at -50, and cut-L");
        assertTrue(deepest.broken() >= -150, "the contract's limit on the slice (5.7): " + deepest);
        final Deepest far = Deepest.of(clean("status", "cut_m", "{'format':1,'duration':20,'boon':{'resistances':{'cantrip:lightning':-60}}}")).orElseThrow();
        assertEquals(-270, far.broken(), "one status more: -135, doubled");
        final Deepest immune = Deepest.of(clean("kind", "k1", "{'format':1,'entities':['minecraft:ravager'],'immunities':{'cantrip:lightning':100}}",
                "kind", "k2", "{'format':1,'immunities':{'cantrip:lightning':100}}")).orElseThrow();
        assertEquals(-50, immune.unbroken(), "with both immune to Lightning: E3's Fire at -25, and cut-F (or Holy at -50)");
    }
}
