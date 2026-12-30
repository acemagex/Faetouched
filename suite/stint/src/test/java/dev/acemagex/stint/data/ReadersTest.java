package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.stint.TestEnv;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The load checks (docs/data-formats-targets-and-sequences.md), with no game. */
class ReadersTest {

    private static final ResourceLocation T = ResourceLocation.parse("mypack:vein");
    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    private static StintData load(final String target, final String sequence, final List<String> log) {
        final Map<ResourceLocation, JsonElement> t = target == null ? Map.of() : Map.of(T, TestEnv.json(target));
        return StintData.readAll(t, Map.of(S, TestEnv.json(sequence)), TestEnv.ENV, log::add);
    }

    private static final String ORE = "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\" }";

    @Test
    void aPlainSequenceAndTargetLoad() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(ORE, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }", log);
        assertEquals(List.of(), log);
        assertTrue(d.target(T).isPresent());
        assertTrue(d.target(T).get().ore());
        assertEquals(1, d.sequence(S).get().steps().size());
    }

    @Test
    void theFloorRefusesFailStintOnOreAtLoad() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(ORE, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:any_fail\", \"on_fail\": \"fail_stint\" } ] }", log);
        assertTrue(d.target(T).isEmpty(), "the ore target is refused");
        assertTrue(d.sequence(S).isPresent(), "the sequence alone still loads: only its use on ore is refused");
        assertTrue(log.get(0).contains("floor") && log.get(0).contains("fail_stint"), log.toString());
    }

    @Test
    void theFloorRefusesALiveSessionAndNoHarvestOnOre() {
        final List<String> log = new ArrayList<>();
        assertTrue(load(ORE, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"stint:live_session\" } ] }", log).target(T).isEmpty());
        assertTrue(load(ORE, "{ \"format\": 1, \"harvest\": false, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }", log).target(T).isEmpty());
    }

    @Test
    void theFloorAllowsOnlyTheToolOnARequiredStep() {
        final List<String> log = new ArrayList<>();
        final String tool = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"needs\": { \"type\": \"heddle:tool_can\", \"ability\": \"pickaxe_dig\" } } ] }";
        final String other = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"needs\": { \"type\": \"heddle:not\", \"condition\": { \"type\": \"heddle:tool_can\", \"ability\": \"pickaxe_dig\" } } } ] }";
        assertTrue(load(ORE, other, log).target(T).isEmpty(), log.toString());
        // without the floor, the same sequence is fine
        assertTrue(load(ORE.replace("\"floor\": \"ore\"", "\"floor\": \"none\""), other, new ArrayList<>()).target(T).isPresent());
        final List<String> toolLog = new ArrayList<>();
        assertTrue(load(ORE, tool, toolLog).target(T).isPresent(), toolLog.toString());
        // an optional step on ore may ask anything
        assertTrue(load(ORE, other.replace("\"type\": \"test:plain\",", "\"type\": \"test:plain\", \"optional\": true,").replace("} ] }", "}, { \"id\": \"b\", \"type\": \"test:plain\" } ] }"),
                new ArrayList<>()).target(T).isPresent());
    }

    @Test
    void aStepTypeMustOfferItsOnFail() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"on_fail\": \"end_with_score\" } ] }", log);
        assertTrue(d.sequence(S).isEmpty());
        assertTrue(log.get(0).contains("does not offer"), log.toString());
    }

    @Test
    void unknownTypesLastOptionalAndDuplicateIdsAreRefused() {
        final List<String> log = new ArrayList<>();
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:nope\" } ] }", log).sequence(S).isEmpty());
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"optional\": true } ] }", log).sequence(S).isEmpty());
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" }, { \"id\": \"a\", \"type\": \"test:plain\" } ] }", log).sequence(S).isEmpty());
        assertTrue(load(null, "{ \"format\": 2, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }", log).sequence(S).isEmpty());
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"surprise\": 1 } ] }", log).sequence(S).isEmpty());
        assertEquals(5, log.size(), log.toString());
    }

    @Test
    void aPackMayNotWriteUnderStint() {
        final List<String> log = new ArrayList<>();
        final StintData d = StintData.readAll(Map.of(), Map.of(ResourceLocation.parse("stint:mine"),
                TestEnv.json("{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }")), TestEnv.ENV, log::add);
        assertTrue(d.sequences().isEmpty());
        assertTrue(log.get(0).contains("stint:"), log.toString());
    }

    @Test
    void aTargetWhoseSequenceDidNotLoadIsRefused() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(ORE, "{ \"format\": 1, \"steps\": [] }", log);
        assertTrue(d.target(T).isEmpty());
        assertEquals(2, log.size(), log.toString());
    }

    @Test
    void aZoneWatchedPastHeddlesCapIsRefused() {
        final List<String> log = new ArrayList<>();
        final String seq = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }";
        final String big = "{ \"format\": 1, \"kind\": \"zone\", \"floor\": \"none\", \"max_size\": [64, 16, 64], \"watch\": { \"above\": 1 }, \"sequence\": \"mypack:seq\" }";
        assertTrue(load(big, seq, log).target(T).isEmpty(), "64 x 17 x 64 is past 65,536");
        assertTrue(load(big.replace("\"above\": 1", "\"above\": 0"), seq, new ArrayList<>()).target(T).isPresent(), "64 x 16 x 64 is exactly the cap");
        assertTrue(load(ORE.replace("}", ", \"watch\": { \"above\": 1 } }"), seq, new ArrayList<>()).target(T).isEmpty(), "watch is for zones");
    }

    @Test
    void aBlobsMaxSizeIsTheFilesUpToStintsCeiling() {
        final String seq = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }";
        final List<String> log = new ArrayList<>();
        assertTrue(load(ORE.replace("}", ", \"max_size\": 65 }"), seq, log).target(T).isEmpty(), "65 is past the ceiling");
        assertTrue(log.get(0).contains("at most " + Readers.MAX_BLOB), log.toString());
        assertTrue(load(ORE.replace("}", ", \"max_size\": 64 }"), seq, new ArrayList<>()).target(T).isPresent(), "64 is the ceiling");
        assertTrue(load(ORE.replace("}", ", \"max_size\": 12 }"), seq, new ArrayList<>()).target(T).isPresent(), "a smaller vein per ore");
    }

    @Test
    void inputsAndYieldsAreRead() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"input\": { \"item\": \"minecraft:stick\", \"count\": 2, \"returns\": \"on_complete\" } } ],"
                + " \"yield\": [ { \"score\": { \"a\": 1 }, \"run\": { \"type\": \"heddle:nothing_here\" } } ] }", log);
        assertEquals(List.of(), log);
        assertTrue(d.sequence(S).get().steps().get(0).input().isPresent());
        assertEquals(1, d.sequence(S).get().yields().size());
        final List<String> bad = new ArrayList<>();
        load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ], \"yield\": [ { \"score\": { \"b\": 1 }, \"run\": { \"type\": \"x:y\" } } ] }", bad);
        assertTrue(bad.get(0).contains("names no step"), bad.toString());
    }
    @Test
    void floorIsRequiredAndAZoneIsNeverOre() {
        final String seq = "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" } ] }";
        final List<String> log = new ArrayList<>();
        assertTrue(load(ORE.replace(" \"floor\": \"ore\",", ""), seq, log).target(T).isEmpty(), "no floor");
        assertTrue(log.get(0).contains("\"floor\" is required"), log.toString());
        assertTrue(load("{ \"format\": 1, \"kind\": \"zone\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\" }", seq, new ArrayList<>()).target(T).isEmpty(), "an ore zone");
    }

    @Test
    void aStepTypesSettingsSitUnderSettings() {
        final List<String> log = new ArrayList<>();
        // test:plain takes no settings: an empty object passes, a key inside it is the type's to refuse, a key beside it is Stint's to refuse
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"settings\": {} } ] }", log).sequence(S).isPresent(), log.toString());
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"settings\": { \"x\": 1 } } ] }", log).sequence(S).isEmpty());
        assertTrue(log.get(log.size() - 1).contains("no settings"), log.toString());
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"x\": 1 } ] }", log).sequence(S).isEmpty());
        assertTrue(log.get(log.size() - 1).contains("go under"), log.toString());
    }

    @Test
    void theMarkIsOnlyFirst() {
        final List<String> log = new ArrayList<>();
        assertTrue(load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\" }, { \"id\": \"m\", \"type\": \"stint:mark\" } ] }", log).sequence(S).isEmpty(), log.toString());
        assertTrue(log.get(0).contains("only the first"), log.toString());
    }

    @Test
    void aLengthIsAQuantity() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(null, "{ \"format\": 1, \"steps\": [ { \"id\": \"a\", \"type\": \"test:plain\", \"length\": { \"type\": \"heddle:sum\", \"terms\": [20, 20] } } ] }", log);
        assertEquals(List.of(), log);
        assertTrue(d.sequence(S).get().steps().get(0).length().isPresent());
    }
}
