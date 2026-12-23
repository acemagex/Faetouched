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
        refuses("cause/bad", "{'format':1,'on':'rain','wear':{'edge':1}}", "one of break_block, damage, hit, use_on_block");
        refuses("cause/bad", "{'format':1,'on':'hit','tools':'my:gone','wear':{'edge':1}}", "at least one tool file that was loaded");
        refuses("cause/bad", "{'format':1,'on':'hit','tools':[],'wear':{'edge':1}}", "leave the key out");
        refuses("cause/bad", "{'format':1,'on':'hit','wear':{}}", "at least one part");
        refuses("cause/bad", "{'format':1,'on':'hit','wear':{'edge':'much'}}", "wear.edge");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:block_is'},'wear':{'edge':1}}", "block: some text");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:block_is','block':'minecraft:stone','blocks':1},'wear':{'edge':1}}", "unknown key \"blocks\"");
        refuses("cause/bad", "{'format':1,'on':'hit','when':{'type':'haftandhelm:part_state','part':'edge'},'wear':{'edge':1}}", "at_least: some text");
    }

    @Test
    void aBadPartTakesItsToolsWithItAndNoMore() {
        final Catalog c = TestEnv.catalog(log::add, "part/haft", "{}");
        assertEquals(Set.of("part my:haft", "tool my:pick"), c.refused().keySet());
        assertEquals(Set.of(ResourceLocation.parse("my:axe")), c.tools().keySet());
    }

    /** A cause about two tools goes on for the good one. */
    @Test
    void aCauseOutlivesOneOfItsTools() {
        final Catalog c = TestEnv.catalog(log::add, "part/haft", "{}", "cause/both", "{'format':1,'on':'hit','tools':['my:pick','my:axe'],'wear':{'edge':1}}");
        assertEquals(Set.of("part my:haft", "tool my:pick"), c.refused().keySet());
        assertEquals(1, c.causes(Cause.On.HIT).size());
        assertTrue(log.stream().anyMatch(line -> line.contains("cause my:both") && line.contains("no tool file my:pick")), TestEnv.all(log));
    }

    @Test
    void aFileThatIsNoJsonIsRefusedToo() {
        final Catalog c = Catalog.read(new Catalog.Files(Map.of(), Map.of(), Map.of(), Map.of("tool my:pick", "it is no JSON")), TestEnv.ENV, log::add);
        assertEquals(Map.of("tool my:pick", "it is no JSON"), c.refused());
        assertEquals(List.of("refused tool my:pick: it is no JSON"), log);
    }

    @Test
    void whatOnlyLooksWrongIsWarnedOf() {
        warns("tool/stick", PICK.replace("my:pick", "my:stick"), "never wear");
        warns("tool/axe", TestEnv.AXE.replace("axe_strip", "axe_stirp"), "\"axe_stirp\"");
        warns("cause/odd", "{'format':1,'on':'hit','wear':{'hilt':1}}", "no tool it is about has a part there");
        warns("cause/odd", "{'format':1,'on':'hit','tools':'my:axe','wear':{'haft':1}}", "no tool it is about has a part there");
        warns("cause/odd", "{'format':1,'on':'hit','wear':{'edge':{'type':'if','condition':{'type':'haftandhelm:part_state','part':'edge','at_least':'blunt'},'then':1,'else':0}}}", "\"blunt\"");
    }

    /** What the server accepted goes over the wire and is read the same again. */
    @Test
    void aClientReadsTheSame() {
        final Catalog server = TestEnv.catalog(log::add, "tool/bad", "{}", "cause/break", "{'format':1,'on':'hit','wear':{'edge':1}}");
        final ByteBuf wire = Unpooled.buffer();
        CatalogValue.STREAM_CODEC.encode(wire, CatalogValue.of(server));
        final Catalog client = Catalog.read(CatalogValue.STREAM_CODEC.decode(wire).files(), TestEnv.ENV, line -> { });
        assertEquals(server.parts(), client.parts());
        assertEquals(server.tools(), client.tools());
        assertEquals(List.of(), client.causes(Cause.On.HIT));
        assertEquals(Set.of(), client.refused().keySet());
    }
}
