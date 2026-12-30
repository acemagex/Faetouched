package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.stint.TestEnv;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.7.0 (docs/data-formats-carving-and-patterns.md): the sequence key {@code remains} read and refused at load, the same way ReadersTest reads sequences. */
class RemainsReadTest {

    private static final ResourceLocation T = ResourceLocation.parse("mypack:vein");
    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final String ORE = "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\" }";
    private static final String ZONE = "{ \"format\": 1, \"kind\": \"zone\", \"floor\": \"none\", \"sequence\": \"mypack:seq\" }";
    private static final String BLOB = "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"none\", \"sequence\": \"mypack:seq\" }";

    private static String seq(final String remains) {
        return "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ], \"remains\": " + remains + " }";
    }

    private static StintData load(final String target, final String sequence, final List<String> log) {
        final Map<ResourceLocation, JsonElement> t = target == null ? Map.of() : Map.of(T, TestEnv.json(target));
        return StintData.readAll(t, Map.of(S, TestEnv.json(sequence)), TestEnv.ENV, log::add);
    }

    private static Defs.RemainsDef ok(final String remains) {
        final List<String> log = new ArrayList<>();
        final StintData d = load(null, seq(remains), log);
        assertEquals(List.of(), log, remains);
        return d.sequence(S).orElseThrow().remains().orElseThrow();
    }

    private static void refused(final String why, final String remains, final String mentions) {
        final List<String> log = new ArrayList<>();
        final StintData d = load(null, seq(remains), log);
        assertTrue(d.sequence(S).isEmpty(), why + ": " + remains);
        assertTrue(log.size() == 1 && log.get(0).contains(mentions), why + ": the log says " + log + ", expected a mention of \"" + mentions + "\"");
    }

    @Test
    void aSequenceWithNoRemainsHasNone() {
        final StintData d = load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }", new ArrayList<>());
        assertTrue(d.sequence(S).orElseThrow().remains().isEmpty());
    }

    @Test
    void itemsRunAndConsumeAreRead() {
        final Defs.RemainsDef r = ok("{ \"items\": [ { \"id\": \"minecraft:stick\", \"count\": 3 }, { \"id\": \"minecraft:coal\" } ],"
                + " \"run\": [ { \"score\": { \"a\": 1 }, \"run\": { \"type\": \"heddle:nothing_here\" } } ], \"consume\": true }");
        assertEquals(2, r.items().size());
        assertEquals(ResourceLocation.parse("minecraft:stick"), r.items().get(0).item());
        assertEquals(3, r.items().get(0).count());
        assertEquals(1, r.items().get(1).count(), "a stack with no count is one item");
        assertEquals(1, r.run().size());
        assertEquals(Map.of("a", 1.0), r.run().get(0).score());
        assertTrue(r.consume());
    }

    @Test
    void everyKeyIsOptionalAndConsumeDefaultsToFalse() {
        final Defs.RemainsDef empty = ok("{ }");
        assertTrue(empty.items().isEmpty() && empty.run().isEmpty() && !empty.consume());
        assertTrue(ok("{ \"consume\": true }").consume());
        assertFalse(ok("{ \"consume\": false, \"items\": [ { \"id\": \"minecraft:stick\", \"count\": 64 } ] }").consume());
        assertEquals(64, ok("{ \"items\": [ { \"id\": \"minecraft:stick\", \"count\": 64 } ] }").items().get(0).count(), "64 is the most");
        assertEquals(8, ok("{ \"items\": [" + stacks(8) + "] }").items().size(), "8 stacks are the most");
    }

    private static String stacks(final int n) {
        final StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(i == 0 ? "" : ", ").append("{ \"id\": \"minecraft:stick\" }");
        return b.toString();
    }

    @Test
    void theStacksAreChecked() {
        refused("9 stacks", "{ \"items\": [" + stacks(9) + "] }", "at most 8");
        refused("count 0", "{ \"items\": [ { \"id\": \"minecraft:stick\", \"count\": 0 } ] }", "count");
        refused("count 65", "{ \"items\": [ { \"id\": \"minecraft:stick\", \"count\": 65 } ] }", "count");
        refused("count 1.5", "{ \"items\": [ { \"id\": \"minecraft:stick\", \"count\": 1.5 } ] }", "count");
        refused("count a string", "{ \"items\": [ { \"id\": \"minecraft:stick\", \"count\": \"2\" } ] }", "count");
        refused("a stack with no id", "{ \"items\": [ { \"count\": 2 } ] }", "id");
        refused("a stack that is no object", "{ \"items\": [ \"minecraft:stick\" ] }", "stack");
        refused("items that is no list", "{ \"items\": { \"id\": \"minecraft:stick\" } }", "items");
    }

    @Test
    void unknownKeysAreRefused() {
        refused("in remains", "{ \"items\": [], \"drop\": true }", "no key \"drop\"");
        refused("in a stack", "{ \"items\": [ { \"id\": \"minecraft:stick\", \"nbt\": {} } ] }", "no key \"nbt\"");
        refused("remains that is no object", "[ ]", "object");
    }

    @Test
    void consumeIsABooleanAndARunScoreNamesAStep() {
        refused("consume a string", "{ \"consume\": \"yes\" }", "true or false");
        refused("consume a number", "{ \"consume\": 1 }", "true or false");
        refused("a run score naming no step", "{ \"run\": [ { \"score\": { \"zz\": 1 }, \"run\": { \"type\": \"heddle:nothing_here\" } } ] }", "names no step");
        refused("a run entry with no outcome", "{ \"run\": [ { \"score\": { \"a\": 1 } } ] }", "run");
        refused("a run that is no list", "{ \"run\": { \"run\": { \"type\": \"heddle:nothing_here\" } } }", "run");
    }

    @Test
    void aStintOnOreNeverFailsSoRemainsThereAreRefused() {
        final Defs.SequenceFile s = load(null, seq("{ \"items\": [ { \"id\": \"minecraft:stick\" } ] }"), new ArrayList<>()).sequence(S).orElseThrow();
        final String why = StintData.floorProblem(s);
        assertTrue(why != null && why.contains("remains"), String.valueOf(why));
        final List<String> log = new ArrayList<>();
        final StintData d = load(ORE, seq("{ \"items\": [ { \"id\": \"minecraft:stick\" } ] }"), log);
        assertTrue(d.target(T).isEmpty(), "the ore target is refused");
        assertTrue(d.sequence(S).isPresent(), "the sequence alone still loads");
        assertTrue(log.get(0).contains("remains"), log.toString());
        // the same sequence on a target with no floor is fine
        assertTrue(load(BLOB, seq("{ \"items\": [ { \"id\": \"minecraft:stick\" } ] }"), new ArrayList<>()).target(T).isPresent());
    }

    @Test
    void consumeIsRefusedOnAZoneButNothingElseIs() {
        final List<String> log = new ArrayList<>();
        assertTrue(load(ZONE, seq("{ \"consume\": true }"), log).target(T).isEmpty());
        assertTrue(log.get(0).contains("zone"), log.toString());
        assertTrue(load(ZONE, seq("{ \"consume\": false, \"items\": [ { \"id\": \"minecraft:stick\" } ] }"), new ArrayList<>()).target(T).isPresent(), "items on a zone are fine");
        assertTrue(load(BLOB, seq("{ \"consume\": true }"), new ArrayList<>()).target(T).isPresent(), "consume on a blob is fine");
    }
}
