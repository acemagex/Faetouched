package dev.acemagex.haftandhelm.data;

import static dev.acemagex.haftandhelm.TestEnv.EDGE;
import static dev.acemagex.haftandhelm.TestEnv.PICK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.haftandhelm.TestEnv;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class CatalogTest {

    private final List<String> log = new ArrayList<>();

    /** The good files and this one: it alone is refused, saying this. */
    private void refuses(final String file, final String json, final String says) {
        log.clear();
        final Catalog c = TestEnv.catalog(log::add, file, json);
        final String name = file.replace("/", " my:");
        assertEquals(Set.of(name), c.refused().keySet(), TestEnv.all(log));
        assertTrue(c.refused().get(name).contains(says), c.refused().get(name));
        final List<String> refusals = log.stream().filter(line -> line.startsWith("refused ")).toList();
        assertEquals(1, refusals.size(), TestEnv.all(log));
        assertTrue(refusals.getFirst().startsWith("refused " + name), refusals.getFirst());
    }

    private void warns(final String file, final String json, final String says) {
        log.clear();
        final Catalog c = TestEnv.catalog(log::add, file, json);
        assertEquals(Set.of(), c.refused().keySet());
        assertEquals(1, log.size(), TestEnv.all(log));
        assertTrue(log.getFirst().contains(says), log.getFirst());
    }

    @Test
    void goodFilesAreRead() {
        final Catalog c = TestEnv.catalog(log::add, "cause/break", "{'format':1,'on':'break_block','tools':'my:pick','when':{'type':'haftandhelm:block_is','block':'#minecraft:logs'},'wear':{'edge':1,'haft':{'type':'haftandhelm:hardness'}}}");
        assertEquals(List.of(), log);
        final Tool pick = c.toolOf(ResourceLocation.parse("my:pick")).orElseThrow();
        assertEquals(List.of("edge", "haft"), List.copyOf(pick.parts().keySet()));
        assertEquals(30, pick.parts().get("edge").most());
        assertEquals(Set.of("axe_strip"), c.toolOf(ResourceLocation.parse("my:axe")).orElseThrow().abilities());
        assertEquals(1, c.causes(Cause.On.BREAK_BLOCK).size());
        assertEquals(0, c.causes(Cause.On.HIT).size());
        assertTrue(c.toolOf(ResourceLocation.parse("my:stick")).isEmpty());
    }

    @Test
    void aBadPartIsRefused() {
        refuses("part/bad", "{'name':'Edge'}", "format");
        refuses("part/bad", EDGE.replace("'most'", "'colour':1,'most'"), "unknown key \"colour\"");
        refuses("part/bad", "{'format':1,'name':'Edge','most':3,'states':[]}", "at least one state");
        refuses("part/bad", EDGE.replace("'from':0", "'from':1"), "begins at 0");
        refuses("part/bad", EDGE.replace("'from':20", "'from':0"), "not past the state before it");
        refuses("part/bad", EDGE.replace("'id':'dull'", "'id':'keen'"), "a second state");
        refuses("part/bad", EDGE.replace("'id':'dull'", "'id':'Dull'"), "is no name");
        refuses("part/bad", EDGE.replace("'fault':true", "'fault':1"), "true or false");
        refuses("part/bad", EDGE.replace("'most':30", "'most':19"), "never be reached");
        refuses("part/bad", EDGE.replace("'most':30", "'most':'30'"), "a number");
        refuses("part/bad", EDGE.replace("'name':'Edge',", ""), "name: some text");
    }

    @Test
    void aBadToolIsRefused() {
        final String bow = PICK.replace("my:pick", "my:bow");
        refuses("tool/bad", bow.replace("my:bow", "my:gone"), "no item my:gone");
        refuses("tool/bad", bow.replace("my:edge", "my:gone"), "no part file my:gone");
        refuses("tool/bad", bow.replace("'edge'", "'The Edge'"), "is no name");
        refuses("tool/bad", "{'format':1,'items':'my:bow','parts':{}}", "1 to 16 parts");
        refuses("tool/bad", "{'format':1,'items':[],'parts':{'edge':'my:edge'}}", "at least one item");
        // read by ID, so the file named later is the one refused
        refuses("tool/zz", PICK, "already belongs to the tool file my:pick");
    }

    @Test
    void aBadCauseIsRefused() {
        refuses("cause/bad", "{'format':1,'on':'rain','wear':{'edge':1}}", "one of break_block, damage, hit, struck, use_on_block, worn");
        refuses("cause/bad", "{'format':1,'on':'hit','by':'minecraft:arrow','wear':{'edge':1}}", "by: only a cause on \"struck\"");
        refuses("cause/bad", "{'format':1,'on':'struck','by':'minecraft:arow','wear':{'edge':1}}", "by: no damage type minecraft:arow exists");
        refuses("cause/bad", "{'format':1,'on':'struck','by':[],'wear':{'edge':1}}", "by: at least one damage type or tag");
        refuses("cause/bad", "{'format':1,'on':'hit','tools':'my:gone','wear':{'edge':1}}", "at least one tool file that was loaded");
        refuses("cause/bad", "{'format':1,'on':'hit','tools':[],'wear':{'edge':1}}", "leave the key out");
        refuses("cause/bad", "{'format':1,'on':'hit','wear':{}}", "at least one part");
        refuses("cause/bad", "{'format':1,'on':'hit','wear':{'edge':'much'}}", "wear.edge");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:block_is'},'wear':{'edge':1}}", "block: some text");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:block_is','block':'minecraft:stone','blocks':1},'wear':{'edge':1}}", "unknown key \"blocks\"");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:part_state','part':'edge'},'wear':{'edge':1}}", "at_least: some text");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:wet','in':'rain'},'wear':{'edge':1}}", "unknown key \"in\"; it takes no settings");
    }

    @Test
    void aBadPartTakesItsToolsWithItAndNoMore() {
        final Catalog c = TestEnv.catalog(log::add, "part/haft", "{}");
        assertEquals(Set.of("part my:haft", "tool my:pick"), c.refused().keySet());
        assertEquals(Set.of(ResourceLocation.parse("my:axe")), c.tools().keySet());
    }

    private static String part(final String symptoms) {
        return "{'format':1,'name':'Head','most':12,'states':[{'id':'tight','name':'tight','from':0},{'id':'loose','name':'loose','from':4,'symptoms':{" + symptoms
                + "}},{'id':'off','name':'off','from':10}]}";
    }

    @Test
    void aBadSymptomIsRefused() {
        refuses("part/head", part("'speed':1"), "states[1].symptoms: unknown key \"speed\"");
        refuses("part/head", part("'mining_speed':-1"), "states[1].symptoms.mining_speed");
        refuses("part/head", part("'protection':11"), "states[1].symptoms.protection");
        refuses("part/head", part(""), "states[1].symptoms: at least one entry");
        refuses("part/head", part("'attributes':{}"), "states[1].symptoms.attributes: at least one entry");
        refuses("part/head", part("'gap':{'chance':1.5}"), "states[1].symptoms.gap.chance");
        refuses("part/head", part("'gap':{'chance':1,'to':'off'}"), "states[1].symptoms.gap: unknown key \"to\"");
        refuses("part/head", part("'attributes':{'minecraft:armour':1}"), "states[1].symptoms.attributes: no attribute minecraft:armour exists");
        refuses("part/head", part("'slips':{'chance':2,'to':'off'}"), "states[1].symptoms.slips.chance");
        refuses("part/head", part("'slips':{'chance':1,'to':'tight'}"), "\"tight\" is no later state");
        refuses("part/head", part("'flies':{'shows':'my:stick','back_to':'off'}"), "\"off\" is no earlier state");
        refuses("part/head", part("'flies':{'shows':'my:gone','back_to':'tight'}"), "no item my:gone exists");
        refuses("part/head", part("'works':false").replace("'most':12", "'most':12,'can_lose':1"), "can_lose");
    }

    private static final String WHET = "{'format':1,'name':'Whetting','where':'hand','parts':'my:edge','with':'my:stone','to':'keen','takes':20}";

    @Test
    void aBadMendIsRefused() {
        refuses("mend/bad", WHET.replace("'hand'", "'forge'"), "one of bench, hand");
        refuses("mend/bad", WHET.replace("my:edge", "my:gone"), "at least one part file that was loaded");
        refuses("mend/bad", WHET.replace("'keen'", "'shiny'"), "my:edge has no state \"shiny\"");
        refuses("mend/bad", WHET.replace("'takes'", "'at_least':'keen','takes'"), "past \"keen\"");
        refuses("mend/bad", WHET.replace("my:stone", "my:gone"), "no item my:gone exists");
        refuses("mend/bad", WHET.replace("'with':'my:stone',", "").replace("'hand'", "'bench'"), "an empty hand takes the tool back");
        refuses("mend/bad", WHET.replace("'with':'my:stone',", "'uses':1,"), "nothing \"uses\" or \"dulls\" could take from");
        refuses("mend/bad", WHET.replace("'takes':20", "'takes':0"), "takes");
        refuses("mend/bad", WHET.replace("'takes':20", "'takes':20,'mark':{'id':'Seam','name':'a seam'}"), "mark.id");
    }

    /** A cause about two tools goes on for the good one. */
    @Test
    void aCauseOutlivesOneOfItsTools() {
        final Catalog c = TestEnv.catalog(log::add, "part/haft", "{}", "cause/both", "{'format':1,'on':'hit','tools':['my:pick','my:axe'],'wear':{'edge':1}}");
        assertEquals(Set.of("part my:haft", "tool my:pick"), c.refused().keySet());
        assertEquals(1, c.causes(Cause.On.HIT).size());
        assertTrue(log.stream().anyMatch(line -> line.contains("cause my:both") && line.contains("no tool file my:pick")), TestEnv.all(log));
    }

    /** And a mend of two parts for the good one. */
    @Test
    void aMendOutlivesOneOfItsParts() {
        final Catalog c = TestEnv.catalog(log::add, "part/haft", "{}", "mend/both", WHET.replace("'my:edge'", "['my:haft','my:edge']"));
        assertEquals(Set.of("part my:haft", "tool my:pick"), c.refused().keySet());
        assertEquals(Set.of(ResourceLocation.parse("my:edge")), c.mends().get(ResourceLocation.parse("my:both")).parts());
        assertTrue(log.stream().anyMatch(line -> line.contains("mend my:both") && line.contains("no part file my:haft")), TestEnv.all(log));
    }

    @Test
    void aFileThatIsNoJsonIsRefusedToo() {
        final Catalog c = Catalog.read(new Catalog.Files(Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of(), Map.of("tool my:pick", "it is no JSON")), TestEnv.ENV, log::add);
        assertEquals(Map.of("tool my:pick", "it is no JSON"), c.refused());
        assertEquals(List.of("refused tool my:pick: it is no JSON"), log);
    }

    @Test
    void whatOnlyLooksWrongIsWarnedOf() {
        warns("tool/stick", PICK.replace("my:pick", "my:stick"), "never wear");
        warns("tool/axe", TestEnv.AXE.replace("axe_strip", "axe_stirp"), "\"axe_stirp\"");
        warns("cause/odd", "{'format':1,'on':'struck','tools':'my:axe','wear':{'edge':1}}", "my:axe is worn by nobody, so nothing is ever \"struck\" to it");
        warns("cause/odd", "{'format':1,'on':'hit','wear':{'hilt':1}}", "no tool it is about has a part there");
        warns("cause/odd", "{'format':1,'on':'hit','tools':'my:axe','wear':{'haft':1}}", "no tool it is about has a part there");
        warns("cause/odd", "{'format':1,'on':'hit','wear':{'edge':{'type':'if','condition':{'type':'haftandhelm:part_state','part':'edge','at_least':'blunt'},'then':1,'else':0}}}", "\"blunt\"");
    }

    // ---- pieces and builds ----

    private static final String HEAD = "{'format':1,'items':'my:head','place':'head','shape':'pick','parts':{'edge':'my:edge'},'mining_speed':2,'too_hard':'#my:hard','attributes':{'minecraft:generic.attack_damage':3},'sound':'my:clang'}";
    private static final String POLE = "{'format':1,'items':['my:pole','#my:poles'],'place':'haft','shape':'long','out_with':['#my:mallets','my:stone']}";
    private static final String BUILD = "{'format':1,'of':{'head':'pick','haft':['long','short']},'makes':'my:pick'}";

    @Test
    void piecesAndABuildAreRead() {
        final Catalog c = TestEnv.catalog(log::add, "piece/head", HEAD, "piece/pole", POLE, "build/pick", BUILD.replace("'long','short'", "'long'"));
        assertEquals(List.of(), log);
        final Piece head = c.pieces().get(ResourceLocation.parse("my:head"));
        assertEquals("head pick 2.0", head.place() + " " + head.shape() + " " + head.miningSpeed());
        assertEquals(Set.of("edge"), head.parts().keySet());
        assertEquals("my:hard", head.tooHard().orElseThrow().location().toString());
        assertEquals(Map.of(ResourceLocation.parse("minecraft:generic.attack_damage"), 3.0), head.attributes());
        assertTrue(head.outWith().isEmpty());
        final Piece pole = c.pieces().get(ResourceLocation.parse("my:pole"));
        assertEquals(1, pole.miningSpeed());
        assertEquals("1 item, 1 tag", pole.outWith().orElseThrow().items().size() + " item, " + pole.outWith().orElseThrow().tags().size() + " tag");
        assertEquals("my:pick", c.builds().get(ResourceLocation.parse("my:pick")).makes().toString());
    }

    @Test
    void aBadPieceIsRefused() {
        refuses("piece/bad", HEAD.replace("my:head", "my:gone"), "no item my:gone");
        refuses("piece/bad", HEAD.replace("'items':'my:head',", ""), "items: at least one item or tag");
        refuses("piece/bad", HEAD.replace("'shape':'pick'", "'shape':'Pick'"), "is no name");
        refuses("piece/bad", HEAD.replace("'place':'head',", ""), "place: some text");
        refuses("piece/bad", HEAD.replace("my:edge", "my:gone"), "no part file my:gone");
        refuses("piece/bad", HEAD.replace("#my:hard", "my:hard"), "is no block tag");
        refuses("piece/bad", HEAD.replace("generic.attack_damage", "damage"), "no attribute minecraft:damage exists");
        refuses("piece/bad", HEAD.replace("'mining_speed':2", "'mining_speed':-1"), "not from 0");
        refuses("piece/bad", POLE.replace("my:stone", "my:gone"), "out_with: no item my:gone");
        refuses("piece/bad", HEAD.replace("'mining_speed':2", "'against':{'minecraft:arow':1}"), "against: no damage type minecraft:arow exists");
        refuses("piece/bad", HEAD.replace("'mining_speed':2", "'against':{'#minecraft:is_fire':1.5}"), "against.#minecraft:is_fire");
        refuses("piece/bad", HEAD.replace("'mining_speed':2", "'against':{}"), "against: at least one entry");
        refuses("piece/bad", HEAD.replace("'minecraft:generic.attack_damage':3", ""), "attributes: at least one entry");
        refuses("piece/bad", HEAD.replace("'mining_speed':2", "'pricks':-1"), "pricks");
    }

    /** What is only worn is told apart from what is used: a cause for the other kind would never come. */
    @Test
    void aGarmentIsStruckAndWornAndNeverUsed() {
        final String coat = "{'format':1,'items':'my:coat','parts':{'edge':'my:edge'}}";
        final Catalog c = TestEnv.catalog(log::add, "tool/coat", coat, "cause/struck", "{'format':1,'on':'struck','tools':'my:coat','by':['minecraft:arrow','#minecraft:is_fire'],'wear':{'edge':1}}",
                "cause/worn", "{'format':1,'on':'worn','tools':'my:coat','wear':{'edge':1}}", "cause/taken", "{'format':1,'on':'damage','tools':'my:coat','wear':{'edge':1}}");
        assertEquals(List.of(), log);
        final DamageMatch by = c.causes(Cause.On.STRUCK).getFirst().by().orElseThrow();
        assertEquals(Set.of(ResourceLocation.parse("minecraft:arrow")), by.types());
        assertEquals(1, by.tags().size());
        TestEnv.catalog(log::add, "tool/coat", coat, "cause/hit", "{'format':1,'on':'hit','tools':'my:coat','wear':{'edge':1}}");
        assertEquals(List.of("cause my:hit: tools: my:coat is worn, not used, so nothing is ever \"hit\" to it"), log);
    }

    @Test
    void anItemIsOnePieceOnly() {
        final Catalog c = TestEnv.catalog(log::add, "piece/head", HEAD, "piece/too", HEAD);
        assertEquals("items: my:head already belongs to the piece file my:head", c.refused().get("piece my:too"));
    }

    @Test
    void aBadBuildIsRefused() {
        log.clear();
        final Map<String, String> bad = Map.of(
                BUILD.replace("'head':'pick','haft':['long','short']", ""), "of: at least one place",
                BUILD.replace("['long','short']", "[]"), "of.haft: at least one shape",
                BUILD.replace("my:pick", "my:gone"), "makes: no item my:gone",
                BUILD.replace("my:pick", "my:stick"), "makes: my:stick is neither a WearingItem nor a WearingArmor",
                BUILD.replace("my:pick", "my:bow"), "makes: no tool file names my:bow",
                BUILD.replace("'makes'", "'may_have':{'haft':'short'},'makes'"), "may_have: \"haft\" is already in \"of\"");
        bad.forEach((json, says) -> {
            final Catalog c = TestEnv.catalog(line -> { }, "piece/head", HEAD, "piece/pole", POLE, "build/bad", json);
            assertTrue(c.refused().getOrDefault("build my:bad", "").contains(says), says + " but " + c.refused());
        });
    }

    @Test
    void whatABuildMakesIsNoPiece() {
        final Catalog c = TestEnv.catalog(line -> { }, "piece/head", HEAD, "piece/pole", POLE, "piece/pick", "{'format':1,'items':'my:pick','place':'arm','shape':'pick'}", "build/bad", BUILD);
        assertEquals("makes: my:pick is a piece itself, by the piece file my:pick, and a tool that was put together is no piece of another", c.refused().get("build my:bad"));
    }

    @Test
    void aShapeThatNoPieceHasIsWarnedOf() {
        final Catalog c = TestEnv.catalog(log::add, "piece/head", HEAD, "piece/pole", POLE, "build/pick", BUILD);
        assertEquals(List.of("build my:pick: of.haft: no piece file has the shape \"short\" there"), log);
        assertEquals(1, c.builds().size());
    }

    private static Build build(final String json) {
        return TestEnv.catalog(line -> { }, "piece/head", HEAD, "piece/pole", POLE, "build/it", json).builds().get(ResourceLocation.parse("my:it"));
    }

    @Test
    void aBuildIsWholeOnceItHasWhatItNeeds() {
        final Build b = build(BUILD.replace("'makes'", "'may_have':{'wrap':'cloth'},'makes'"));
        assertEquals(Build.Fit.BEGUN, b.fit(Map.of()));
        assertEquals(Build.Fit.BEGUN, b.fit(Map.of("wrap", "cloth")));
        assertEquals(Build.Fit.BEGUN, b.fit(Map.of("head", "pick")));
        assertEquals(List.of("haft"), b.lacks(Map.of("head", "pick")));
        assertEquals(Build.Fit.WHOLE, b.fit(Map.of("head", "pick", "haft", "short")));
        assertEquals(Build.Fit.WHOLE, b.fit(Map.of("head", "pick", "haft", "long", "wrap", "cloth")));
        assertEquals(Build.Fit.NOT, b.fit(Map.of("head", "axe")));
        assertEquals(Build.Fit.NOT, b.fit(Map.of("head", "pick", "haft", "long", "wrap", "leather")));
        assertEquals(Build.Fit.NOT, b.fit(Map.of("head", "pick", "haft", "long", "lining", "cloth")));
        assertEquals(List.of("head", "haft", "wrap"), b.places());
    }

    /** Two builds clash only where one set of pieces could be both. */
    @Test
    void twoBuildsOfTheSamePiecesAreRefused() {
        final String wedged = BUILD.replace("'long','short'", "'long'").replace("'haft'", "'joint':'wedge','haft'");
        final String[] fine = {BUILD, wedged, BUILD.replace("'pick'", "'axe'")};
        final String[] clash = {BUILD.replace("'long','short'", "'short','bent'"), wedged.replace("'makes'", "'may_have':{'wrap':'cloth'},'makes'")};
        final Catalog c = TestEnv.catalog(line -> { }, "build/a", fine[0], "build/b", fine[1], "build/c", fine[2], "build/d", clash[0], "build/e", clash[1]);
        assertEquals(Map.of("build my:d", "of: the same pieces could be the build my:a", "build my:e", "of: the same pieces could be the build my:b"), c.refused());
        // what one may have and the other needs: without it they differ, with it they do not
        assertEquals(Set.of("build my:b"), TestEnv.catalog(line -> { }, "build/a", BUILD.replace("'makes'", "'may_have':{'joint':'wedge'},'makes'"), "build/b", wedged).refused().keySet());
    }

    @Test
    void aCauseMayWearWhatOnlyAPieceBrings() {
        TestEnv.catalog(log::add, "piece/head", HEAD.replace("'edge':", "'tang':"), "cause/tang", "{'format':1,'on':'hit','wear':{'tang':1}}");
        assertEquals(List.of(), log);
    }

    /** What the server accepted goes over the wire and is read the same again. */
    @Test
    void aClientReadsTheSame() {
        final Catalog server = TestEnv.catalog(log::add, "tool/bad", "{}", "piece/head", HEAD, "piece/pole", POLE, "build/pick", BUILD, "part/head", part("'works':false,'slips':{'chance':0.5,'to':'off'}"), "mend/whet", WHET, "cause/break", "{'format':1,'on':'hit','wear':{'edge':1}}",
                "trait/any", "{'format':1,'name':'Any','when':{'type':'compare','left':1,'op':'>','right':0},'pricks':1}");
        final ByteBuf wire = Unpooled.buffer();
        CatalogValue.STREAM_CODEC.encode(wire, CatalogValue.of(server));
        final Catalog client = Catalog.read(CatalogValue.STREAM_CODEC.decode(wire).files(), TestEnv.ENV, line -> { });
        assertEquals(server.parts(), client.parts());
        assertEquals(server.tools(), client.tools());
        assertEquals(server.pieces(), client.pieces());
        assertEquals("Any", client.traits().get(ResourceLocation.parse("my:any")).name());
        assertEquals(server.traits().get(ResourceLocation.parse("my:any")).source(), client.traits().get(ResourceLocation.parse("my:any")).source());
        assertEquals(Map.of(), client.builds());
        assertEquals(server.mends(), client.mends());
        assertEquals(List.of(), client.causes(Cause.On.HIT));
        assertEquals(Set.of(), client.refused().keySet());
    }
}
