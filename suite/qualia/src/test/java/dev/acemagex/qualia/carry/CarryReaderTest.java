package dev.acemagex.qualia.carry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.TestQualia;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.quale.QualeSet;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The carry file: what loads, and every refusal, each naming its file. */
class CarryReaderTest {

    /** p:purity a percentage on items and fluids (weighted, bands); p:cut levels on items, no combine; p:marks labels (union). */
    static final QualeSet QUALIA = new QualeSet(List.of(
            TestQualia.quale("p:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"fluid\"],\"combine\":\"weighted\",\"colour\":\"gold\","
                    + "\"bands\":[{\"to\":19,\"band\":\"bad\"},{\"from\":20,\"to\":79,\"band\":\"middle\"},{\"from\":80,\"band\":\"good\"}]}"),
            TestQualia.quale("p:cut", "{\"format\":1,\"shape\":{\"type\":\"levels\",\"steps\":[\"rough\",\"fair\",\"clean\"]},\"carriers\":[\"item\"],\"colour\":\"gray\"}"),
            TestQualia.quale("p:marks", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"a\",\"b\",\"weak\",\"strong\"],\"groups\":[[\"weak\",\"strong\"]]},"
                    + "\"carriers\":[\"item\",\"fluid\"],\"combine\":\"union\",\"colour\":\"aqua\"}")));
    static final CarryReader READER = new CarryReader(QUALIA.lookup(), s -> !s.id().getPath().equals("missing"));
    static final ResourceLocation ID = TestQualia.id("pack:refine");

    static DataResult<CarryRule> read(final String json) {
        return READER.read(ID, CarryReader.fileOf(ID), JsonParser.parseString(json));
    }

    static CarryRule rule(final String entries) {
        return read("{\"format\":1,\"target\":\"pack:refine_ore\",\"carry\":[" + entries + "]}").getOrThrow();
    }

    private static void refused(final String json, final String expect) {
        final DataResult<CarryRule> r = read(json);
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        final String m = r.error().get().message();
        assertTrue(m.startsWith("pack:qualia/carry/refine.json: "), "names its file: " + m);
        assertTrue(m.contains(expect), "says why (" + expect + "): " + m);
    }

    private static void refusedEntry(final String entry, final String expect) {
        refused("{\"format\":1,\"target\":\"pack:refine_ore\",\"carry\":[" + entry + "]}", expect);
    }

    @Test
    void readsAFullRule() {
        final CarryRule r = rule("{\"quale\":\"p:purity\",\"from\":[\"#c:raw_materials/iron\",{\"fluid\":\"minecraft:water\"}],\"aggregate\":\"lowest\","
                + "\"through\":{\"offset\":-5},\"to\":[\"minecraft:iron_ingot\"]},{\"quale\":\"p:cut\",\"value\":\"rough\",\"to\":[{\"item\":\"*\"}]}");
        assertEquals(TestQualia.id("pack:refine_ore"), r.target());
        assertEquals(2, r.entries().size());
        final CarryRule.Entry e = r.entries().get(0);
        assertEquals("lowest", e.combining().orElseThrow().rule());
        assertEquals(Selector.Match.TAG, e.from().get(0).match());
        assertEquals(new Through.Offset(-5), e.through().orElseThrow());
        assertEquals(1, r.entries().get(1).value().getAsInt());
    }

    @Test
    void aggregateDefaultsToTheQualesCombine() {
        assertEquals("weighted", rule("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"to\":[\"minecraft:iron_ingot\"]}").entries().get(0).combining().orElseThrow().rule());
    }

    @Test
    void meanAndShares() {
        final CarryRule.Entry mean = rule("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":\"mean\",\"to\":[\"minecraft:iron_ingot\"]}").entries().get(0);
        assertTrue(mean.mean());
        assertEquals("weighted", mean.combining().orElseThrow().rule());
        assertEquals(10, rule("{\"quale\":\"p:marks\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":{\"rule\":\"union\",\"min_share\":10},\"to\":[\"minecraft:iron_ingot\"]}")
                .entries().get(0).combining().orElseThrow().minShare());
    }

    @Test
    void refusesTheFileItself() {
        refused("[]", "one JSON object");
        refused("{\"target\":\"pack:x\",\"carry\":[]}", "format");
        refused("{\"format\":1,\"target\":\"pack:x\",\"carry\":[],\"extra\":1}", "unknown key \"extra\"");
        refused("{\"format\":1,\"carry\":[{}]}", "\"target\" is required");
        refused("{\"format\":1,\"target\":\"pack:x\",\"carry\":[]}", "one or more entries");
        final DataResult<CarryRule> ns = READER.read(TestQualia.id("minecraft:x"), CarryReader.fileOf(TestQualia.id("minecraft:x")),
                JsonParser.parseString("{\"format\":1,\"target\":\"pack:x\",\"carry\":[{\"quale\":\"p:cut\",\"value\":\"fair\",\"to\":[\"minecraft:iron_ingot\"]}]}"));
        assertTrue(ns.error().orElseThrow().message().contains("own namespace"));
    }

    @Test
    void refusesBadEntries() {
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"to\":[\"minecraft:iron_ingot\"],\"colour\":1}", "unknown key \"colour\"");
        refusedEntry("{\"from\":[\"minecraft:raw_iron\"],\"to\":[\"minecraft:iron_ingot\"]}", "\"quale\" is required");
        refusedEntry("{\"quale\":\"p:nope\",\"value\":1,\"to\":[\"minecraft:iron_ingot\"]}", "no quale p:nope is declared");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"value\":5,\"to\":[\"minecraft:iron_ingot\"]}", "not several");
        refusedEntry("{\"quale\":\"p:purity\",\"to\":[\"minecraft:iron_ingot\"]}", "not none");
        refusedEntry("{\"quale\":\"p:purity\",\"value\":5,\"aggregate\":\"lowest\",\"to\":[\"minecraft:iron_ingot\"]}", "go with \"from\"");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[],\"to\":[\"minecraft:iron_ingot\"]}", "\"from\" is a list of one or more");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"to\":[]}", "\"to\" is a list of one or more");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"]}", "\"to\" is required");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[{\"block\":\"x:y\"}],\"to\":[\"minecraft:iron_ingot\"]}", "one key, \"item\", \"fluid\" or \"slot\"");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"raw_iron\"],\"to\":[\"minecraft:iron_ingot\"]}", "not an ID");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:missing\"],\"to\":[\"minecraft:iron_ingot\"]}", "no item minecraft:missing is registered");
        refusedEntry("{\"quale\":\"p:cut\",\"value\":\"fair\",\"to\":[{\"fluid\":\"minecraft:water\"}]}", "does not sit on fluids");
        refusedEntry("{\"quale\":\"p:purity\",\"value\":101,\"to\":[\"minecraft:iron_ingot\"]}", "\"value\"");
        refusedEntry("{\"quale\":\"p:purity\",\"value\":5,\"to\":[\"minecraft:iron_ingot\"]},{\"quale\":\"p:purity\",\"value\":6,\"to\":[\"minecraft:iron_ingot\"]}",
                "earlier entry too");
    }

    @Test
    void refusesBadAggregatesAndThrough() {
        // the contract's refusal, read as: an entry with from on a quale with no combine must name an aggregate
        refusedEntry("{\"quale\":\"p:cut\",\"from\":[\"minecraft:raw_iron\"],\"to\":[\"minecraft:iron_ingot\"]}", "must name an \"aggregate\"");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":\"union\",\"to\":[\"minecraft:iron_ingot\"]}", "not \"union\"");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":{\"rule\":\"weighted\",\"min_share\":10},\"to\":[\"minecraft:iron_ingot\"]}", "takes no \"min_share\"");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":{\"rule\":\"lowest\",\"min_share\":51},\"to\":[\"minecraft:iron_ingot\"]}", "1 to 50");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":{\"rule\":\"mean\",\"min_share\":5},\"to\":[\"minecraft:iron_ingot\"]}", "\"mean\" takes no");
        // mean is weighted with every amount 1: a labels quale has no average
        refusedEntry("{\"quale\":\"p:marks\",\"from\":[\"minecraft:raw_iron\"],\"aggregate\":\"mean\",\"to\":[\"minecraft:iron_ingot\"]}", "does not allow");
        refusedEntry("{\"quale\":\"p:marks\",\"from\":[\"minecraft:raw_iron\"],\"through\":{\"offset\":1},\"to\":[\"minecraft:iron_ingot\"]}", "no way back from a number");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"through\":{\"offset\":1,\"points\":[]},\"to\":[\"minecraft:iron_ingot\"]}", "one key");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"through\":{\"points\":[[0,0]]},\"to\":[\"minecraft:iron_ingot\"]}", "two or more");
        refusedEntry("{\"quale\":\"p:purity\",\"from\":[\"minecraft:raw_iron\"],\"through\":{\"points\":[[5,0],[5,9]]},\"to\":[\"minecraft:iron_ingot\"]}", "above the one before");
    }

    @Test
    void oneRulePerTargetTheLaterIdRefused() {
        final String json = "{\"format\":1,\"target\":\"pack:same\",\"carry\":[{\"quale\":\"p:cut\",\"value\":\"fair\",\"to\":[\"minecraft:iron_ingot\"]}]}";
        final CarryRules.Loaded loaded = CarryRules.load(Map.of(TestQualia.id("pack:b"), JsonParser.parseString(json), TestQualia.id("pack:a"), JsonParser.parseString(json)), READER);
        assertEquals(TestQualia.id("pack:a"), loaded.rules().get(TestQualia.id("pack:same")).id());
        final String why = loaded.refused().get(CarryReader.fileOf(TestQualia.id("pack:b")));
        assertTrue(why.contains("pack:qualia/carry/a.json already sits on pack:same"), why);
    }

    static Quale q(final String id) {
        return QUALIA.get(TestQualia.id(id)).orElseThrow();
    }
}
