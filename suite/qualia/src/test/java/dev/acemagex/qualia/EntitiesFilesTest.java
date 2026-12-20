package dev.acemagex.qualia;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.qualia.api.Carrier;
import dev.acemagex.qualia.api.DeathRule;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.carry.CarryRule;
import dev.acemagex.qualia.life.DeathCopy;
import dev.acemagex.qualia.life.LifeReader;
import dev.acemagex.qualia.life.LifeRule;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * 0.4.0's files, read with no game: a quale on entities and its {@code on_death}, the death copy, and the breeding and
 * spawn files (their other refusals, one case each, are in LifeRefusalsTest). What needs an entity (the hooks, the
 * writes) is the test world's H8.
 */
class EntitiesFilesTest {

    private static void refused(final String id, final String json, final String expect) {
        final DataResult<Quale> r = TestQualia.read(id, json);
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        assertTrue(r.error().get().message().contains(expect), "says why (" + expect + "): " + r.error().get().message());
    }

    // ---- the quale file

    @Test
    void entityCarrierNeedsNoCombine() {
        final Quale q = TestQualia.quale("m:vigour", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"]}");
        assertTrue(q.carries(Carrier.ENTITY));
        assertTrue(q.combine().isEmpty());
        assertEquals(DeathRule.CLEAR, q.onDeath(), "the default is clear");
        final Quale both = TestQualia.quale("m:b", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\",\"entity\"]}");
        assertEquals(Set.of(Carrier.ITEM, Carrier.ENTITY), both.carriers());
    }

    @Test
    void onDeathForms() {
        assertEquals(DeathRule.KEEP, TestQualia.quale("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":\"keep\"}").onDeath());
        assertEquals(DeathRule.CLEAR, TestQualia.quale("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":\"clear\"}").onDeath());
        final DeathRule d = TestQualia.quale("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],"
                + "\"on_death\":{\"keep\":true,\"then\":{\"type\":\"qualia:set_quale\",\"quale\":\"m:a\",\"value\":5}}}").onDeath();
        assertTrue(d.keep());
        assertEquals("qualia:set_quale", d.then().orElseThrow().getAsJsonObject().get("type").getAsString());
        assertFalse(TestQualia.quale("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],"
                + "\"on_death\":{\"keep\":false,\"then\":[]}}").onDeath().keep());
    }

    @Test
    void onDeathRefusals() {
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"on_death\":\"keep\"}", "does not list \"entity\"");
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":\"forget\"}", "\"on_death\" is \"clear\", \"keep\"");
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":{\"then\":[]}}", "\"keep\" is required");
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":{\"keep\":true}}", "\"then\" is required");
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":{\"keep\":true,\"then\":[],\"x\":1}}", "unknown key \"x\"");
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":5}", "\"on_death\" is \"clear\", \"keep\"");
    }

    @Test
    void pickIsNeverACombine() {
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"fluid\"],\"combine\":\"pick\"}", "aggregate only, never a quale's combine");
        refused("m:a", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"],\"combine\":{\"rule\":\"pick_each\"}}", "aggregate only");
    }

    // ---- the death copy

    static final QualeSet DEATH = new QualeSet(List.of(
            TestQualia.quale("m:kept", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":\"keep\"}"),
            TestQualia.quale("m:gone", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:then", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"on_death\":{\"keep\":false,\"then\":[]}}")));

    private static QualiaValues values(final Object... kv) {
        final Map<ResourceLocation, Integer> m = new TreeMap<>(QualeSet.ORDER);
        for (int i = 0; i < kv.length; i += 2) m.put(TestQualia.id((String) kv[i]), (Integer) kv[i + 1]);
        return QualiaValues.of(m);
    }

    @Test
    void deathCopyKeepsByEachQuale() {
        final QualiaValues kept = DeathCopy.kept(values("m:kept", 40, "m:gone", 30, "m:then", 20, "m:undeclared", 7), DEATH.lookup());
        assertEquals(Map.of(TestQualia.id("m:kept"), 40, TestQualia.id("m:undeclared"), 7), Map.copyOf(kept.map()),
                "keep stays, clear and keep:false go, an undeclared quale's value is kept untouched");
        assertNull(DeathCopy.kept(values("m:gone", 30), DEATH.lookup()), "nothing kept: no values at all");
        assertNull(DeathCopy.kept(null, DEATH.lookup()));
    }

    // ---- breeding and spawn files

    static final QualeSet LIFE = new QualeSet(List.of(
            TestQualia.quale("m:coat", "{\"format\":1,\"shape\":{\"type\":\"labels\",\"labels\":[\"silver\",\"dusk\",\"moonlit\"]},\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:vigour", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"entity\"],\"combine\":\"weighted\"}"),
            TestQualia.quale("m:grit", "{\"format\":1,\"shape\":{\"type\":\"number\",\"min\":0,\"max\":10,\"decimals\":1},\"carriers\":[\"entity\"]}"),
            TestQualia.quale("m:purity", "{\"format\":1,\"shape\":\"percentage\",\"carriers\":[\"item\"]}")));
    static final Outcome NOTHING = new Outcome() {
        @Override
        public void apply(final dev.acemagex.heddle.api.RuleContext ctx, final dev.acemagex.heddle.api.Outputs outputs) {
        }

        @Override
        public JsonElement source() {
            return new com.google.gson.JsonArray();
        }
    };
    static final Quantity SEVEN = new Quantity() {
        @Override
        public double value(final dev.acemagex.heddle.api.RuleContext ctx) {
            return 7;
        }

        @Override
        public JsonElement source() {
            return new com.google.gson.JsonPrimitive(7);
        }
    };
    static final LifeReader READER = new LifeReader(LIFE.lookup(), rl -> rl.toString().startsWith("minecraft:"),
            json -> json.isJsonPrimitive() && json.getAsString().equals("bad") ? DataResult.error(() -> "unreadable") : DataResult.success(NOTHING),
            json -> json.isJsonPrimitive() && json.getAsString().equals("bad") ? DataResult.error(() -> "unreadable") : DataResult.success(SEVEN));
    static final ResourceLocation RULE = TestQualia.id("pack:rule");

    private static DataResult<LifeRule> life(final LifeRule.Kind kind, final String json) {
        return READER.read(kind, RULE, LifeReader.fileOf(kind, RULE), JsonParser.parseString(json));
    }

    private static void lifeRefused(final LifeRule.Kind kind, final String json, final String expect) {
        final DataResult<LifeRule> r = life(kind, json);
        assertTrue(r.error().isPresent(), "should be refused: " + json);
        final String m = r.error().get().message();
        assertTrue(m.startsWith("pack:" + kind.folder() + "/rule.json: "), "names its file: " + m);
        assertTrue(m.contains(expect), "says why (" + expect + "): " + m);
    }

    @Test
    void inheritIsShortForPickEachFromBothParents() {
        final LifeRule r = life(LifeRule.Kind.BREEDING, "{\"format\":1,\"entities\":[\"minecraft:cow\",\"#pack:beasts\"],\"inherit\":[\"m:coat\",\"m:vigour\"]}").getOrThrow();
        assertEquals(Set.of(TestQualia.id("minecraft:cow")), r.types());
        assertEquals(Set.of(TestQualia.id("pack:beasts")), r.tags());
        assertEquals(2, r.entries().size());
        final LifeRule.Entry e = r.entries().get(0);
        assertEquals(List.of("parent_a", "parent_b"), e.from());
        assertEquals(CarryRule.Pick.EACH, e.pick());
        assertEquals(List.of("offspring"), e.to());
        assertTrue(r.outcome().isEmpty());
    }

    @Test
    void breedingEntriesAndTheOutcome() {
        final LifeRule r = life(LifeRule.Kind.BREEDING, "{\"format\":1,\"entities\":[\"minecraft:cow\"],"
                + "\"carry\":[{\"quale\":\"m:vigour\",\"from\":[\"parent_a\",\"parent_b\"],\"aggregate\":\"mean\",\"through\":{\"offset\":5}},"
                + "{\"quale\":\"m:grit\",\"number\":7,\"to\":[\"offspring\",\"parent_a\"]}],\"outcome\":[]}").getOrThrow();
        assertEquals("weighted", r.entries().get(0).combining().orElseThrow().rule(), "mean is weighted: every entity counts 1");
        assertTrue(r.entries().get(1).number().isPresent());
        assertEquals(List.of("offspring", "parent_a"), r.entries().get(1).to());
        assertTrue(r.outcome().isPresent());
        assertEquals(CarryRule.Pick.EACH, life(LifeRule.Kind.BREEDING, "{\"format\":1,\"entities\":[\"minecraft:cow\"],"
                + "\"carry\":[{\"quale\":\"m:vigour\",\"from\":[\"parent_a\",\"parent_b\"],\"aggregate\":\"pick\"}]}").getOrThrow().entries().get(0).pick(),
                "pick over entities is pick_each: every entity counts 1");
    }

    @Test
    void breedingRefusals() {
        final LifeRule.Kind b = LifeRule.Kind.BREEDING;
        lifeRefused(b, "{\"format\":1,\"inherit\":[\"m:coat\"]}", "\"entities\" is a list");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"other:thing\"],\"inherit\":[\"m:coat\"]}", "no entity type other:thing is registered");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"cow\"],\"inherit\":[\"m:coat\"]}", "is not an ID");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"]}", "at least one of \"inherit\", \"carry\" and \"outcome\"");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:purity\"]}", "does not sit on entities");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:nope\"]}", "no quale m:nope is declared");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:coat\"],\"carry\":[{\"quale\":\"m:coat\",\"value\":\"dusk\"}]}", "written twice");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":[{\"quale\":\"m:vigour\",\"from\":[\"offspring\"],\"aggregate\":\"mean\"}]}", "names subjects");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":[{\"quale\":\"m:vigour\",\"from\":[{\"item\":\"*\"}],\"aggregate\":\"mean\"}]}", "names subjects");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":[{\"quale\":\"m:coat\",\"from\":[\"parent_a\"]}]}", "must name an \"aggregate\"");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":[{\"quale\":\"m:vigour\",\"value\":5,\"number\":5}]}", "not several");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"carry\":[{\"quale\":\"m:coat\",\"number\":1}]}", "no way back from a number");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"outcome\":\"bad\"}", "\"outcome\": unreadable");
        lifeRefused(b, "{\"format\":1,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:coat\"],\"spawn_types\":[\"natural\"]}", "unknown key \"spawn_types\"");
        lifeRefused(b, "{\"format\":2,\"entities\":[\"minecraft:cow\"],\"inherit\":[\"m:coat\"]}", "format");
    }

    @Test
    void spawnFiles() {
        final LifeRule r = life(LifeRule.Kind.SPAWN, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"spawn_types\":[\"natural\",\"spawner\"],"
                + "\"player_within\":64,\"outcome\":{\"type\":\"qualia:set_quale_from_number\",\"quale\":\"m:grit\",\"number\":{\"type\":\"m:progress\",\"subject\":\"player\"}}}").getOrThrow();
        assertEquals(Set.of("natural", "spawner"), r.spawnTypes());
        assertEquals(64, r.playerWithin());
        assertTrue(r.readsPlayer());
        assertEquals(128, life(LifeRule.Kind.SPAWN, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"outcome\":[]}").getOrThrow().playerWithin());
        final LifeRule.Kind s = LifeRule.Kind.SPAWN;
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"]}", "\"outcome\" is required");
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"spawn_types\":[\"teleport\"],\"outcome\":[]}", "is not a spawn type");
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"spawn_types\":[\"structure\"],\"outcome\":[]}", "world generation");
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"spawn_types\":[\"chunk_generation\"],\"outcome\":[]}", "world generation");
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"player_within\":0,\"outcome\":[]}", "from 1 to 256");
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"player_within\":257,\"outcome\":[]}", "from 1 to 256");
        lifeRefused(s, "{\"format\":1,\"entities\":[\"minecraft:zombie\"],\"inherit\":[\"m:coat\"],\"outcome\":[]}", "unknown key \"inherit\"");
    }

    @Test
    void whetherAnOutcomeMayReadAPlayer() {
        assertTrue(LifeReader.mayReadPlayer(JsonParser.parseString("{\"type\":\"qualia:set_quale\",\"subject\":\"player\",\"quale\":\"m:a\",\"value\":1}")));
        assertTrue(LifeReader.mayReadPlayer(JsonParser.parseString("{\"type\":\"qualia:set_quale_from_number\",\"quale\":\"m:a\",\"number\":{\"type\":\"mypack:progress\"}}")),
                "a script's type may read the actor");
        assertFalse(LifeReader.mayReadPlayer(JsonParser.parseString("{\"type\":\"qualia:set_quale_from_number\",\"quale\":\"m:a\",\"number\":{\"type\":\"random\",\"min\":1,\"max\":5}}")),
                "Heddle's and Qualia's own types read no player unless it is named");
        assertFalse(LifeReader.mayReadPlayer(JsonParser.parseString("[{\"type\":\"heddle:sequence\",\"outcomes\":[]}]")));
    }
}
