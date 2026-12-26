package dev.acemagex.stint.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.data.Defs.ClockDef;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.record.Rec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.8.0 (docs/api-sketch-0.8.md, sections 5 to 7): the sequence's clock and {@code ended_by} read at load, unscored steps and a clock run out in a yield's mean, and the clock in the record. */
class ClockTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    /** The veins' new order, with {@code trace}'s and the sequence's extra keys as given. */
    private static String vein(final String traceKeys, final String more) {
        return "{ \"format\": 1, \"steps\": [ { \"id\": \"mark\", \"type\": \"stint:mark\" },"
                + " { \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"count\": 3 } },"
                + " { \"id\": \"trace\", \"type\": \"stint:trace\"" + traceKeys + ", \"settings\": { \"path\": { \"type\": \"stint:web\", \"along\": \"spikes\" } } },"
                + " { \"id\": \"hammer\", \"type\": \"stint:hammer\", \"settings\": { \"props\": \"spikes\" } } ]" + more + " }";
    }

    private static Optional<SequenceFile> load(final String json, final List<String> log) {
        return StintData.readAll(Map.of(), Map.<ResourceLocation, JsonElement>of(S, TestEnv.json(json)), TestEnv.ENV, log::add).sequence(S);
    }

    private static void refused(final String why, final String json) {
        assertTrue(load(json, new ArrayList<>()).isEmpty(), why + ": " + json);
    }

    private static final String CLOCK = ", \"clock\": { \"from\": \"trace\", \"through\": \"hammer\", \"length\": 600, \"zero\": [\"spikes\", \"trace\"] }";

    /** 0.11.0: the same order with the web chiselled. */
    @Test
    void aChiselStandsWhereTheTraceStood() {
        final String chiselled = vein(", \"ended_by\": \"hammer\"", CLOCK).replace("stint:trace", "stint:chisel");
        assertTrue(load(chiselled, new ArrayList<>()).isPresent());
        refused("a chisel is never optional", vein(", \"optional\": true", "").replace("stint:trace", "stint:chisel"));
        refused("its web lies along a set_props step before it", vein("", "").replace("stint:trace", "stint:chisel").replace("\"along\": \"spikes\"", "\"along\": \"mark\""));
        refused("and not along one after it", vein("", "").replace("stint:trace", "stint:chisel").replace("\"along\": \"spikes\"", "\"along\": \"hammer\""));
    }

    @Test
    void theNewOrderLoads() {
        final List<String> log = new ArrayList<>();
        final SequenceFile s = load(vein(", \"ended_by\": \"hammer\"", CLOCK), log).orElseThrow(() -> new AssertionError(log.toString()));
        assertEquals(Optional.of("hammer"), s.steps().get(2).endedBy());
        final ClockDef c = s.clock().orElseThrow();
        assertEquals("trace", c.from());
        assertEquals("hammer", c.through());
        assertEquals(Set.of("spikes", "trace"), c.zero());
        assertTrue(load(vein("", ""), log).orElseThrow().clock().isEmpty(), "no clock unless asked");
    }

    @Test
    void aClockOrAnEndThatCannotWorkIsRefused() {
        refused("ended by an earlier step", vein(", \"ended_by\": \"spikes\"", ""));
        refused("ended by itself", vein(", \"ended_by\": \"trace\"", ""));
        refused("ended by no step", vein(", \"ended_by\": \"pop\"", ""));
        refused("from after through", vein("", ", \"clock\": { \"from\": \"hammer\", \"through\": \"trace\", \"length\": 600, \"zero\": [\"trace\"] }"));
        refused("through no step", vein("", ", \"clock\": { \"from\": \"trace\", \"through\": \"pop\", \"length\": 600, \"zero\": [\"trace\"] }"));
        refused("no length", vein("", ", \"clock\": { \"from\": \"trace\", \"through\": \"hammer\", \"zero\": [\"trace\"] }"));
        refused("costs nothing", vein("", ", \"clock\": { \"from\": \"trace\", \"through\": \"hammer\", \"length\": 600, \"zero\": [] }"));
        refused("costs a step after it", vein("", ", \"clock\": { \"from\": \"spikes\", \"through\": \"trace\", \"length\": 600, \"zero\": [\"hammer\"] }"));
        refused("costs a step twice", vein("", ", \"clock\": { \"from\": \"trace\", \"through\": \"hammer\", \"length\": 600, \"zero\": [\"trace\", \"trace\"] }"));
        refused("an unknown key", vein("", ", \"clock\": { \"from\": \"trace\", \"through\": \"hammer\", \"length\": 600, \"zero\": [\"trace\"], \"fails\": true }"));
        refused("through a step with a deadline of its own", vein("", CLOCK).replace("\"type\": \"stint:hammer\"", "\"type\": \"stint:hammer\", \"length\": 100"));
        refused("over a live session", "{ \"format\": 1, \"steps\": [ { \"id\": \"plot\", \"type\": \"stint:live_session\" }, { \"id\": \"end\", \"type\": \"test:plain\" } ],"
                + " \"clock\": { \"from\": \"plot\", \"through\": \"end\", \"length\": 600, \"zero\": [\"plot\"] } }");
        refused("a live session ended by a later step", "{ \"format\": 1, \"steps\": [ { \"id\": \"plot\", \"type\": \"stint:live_session\", \"ended_by\": \"end\" }, { \"id\": \"end\", \"type\": \"test:plain\" } ] }");
        // a web along a step that sets no props, and a hammer on one
        refused("a web along the mark", vein("", "").replace("\"along\": \"spikes\"", "\"along\": \"mark\""));
        refused("a hammer on the mark", vein("", "").replace("\"props\": \"spikes\"", "\"props\": \"mark\""));
        // 0.23.0: another mod's step may set what a hammer strikes, and only a hammer
        final String others = "{ \"format\": 1, \"steps\": [ { \"id\": \"wedges\", \"type\": \"test:plain\" }, { \"id\": \"drive\", \"type\": \"stint:hammer\", \"settings\": { \"props\": \"wedges\" } } ] }";
        assertTrue(load(others, new ArrayList<>()).isPresent(), "a hammer on another mod's step");
        refused("a hammer on a step after it", others.replace("\"props\": \"wedges\"", "\"props\": \"drive\""));
        refused("a drive on another mod's step", others.replace("stint:hammer", "stint:drive"));
        refused("an optional hammer", "{ \"format\": 1, \"steps\": [ { \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"count\": 3 } },"
                + " { \"id\": \"hammer\", \"type\": \"stint:hammer\", \"optional\": true, \"settings\": { \"props\": \"spikes\" } }, { \"id\": \"end\", \"type\": \"test:plain\" } ] }");
    }

    private static Rec rec(final SequenceFile seq) {
        final TargetIdentity id = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld")),
                new TargetId.AtBlock(BlockPos.ZERO));
        final Rec r = new Rec(new Target(id, List.of(BlockPos.ZERO), new CompoundTag()), ResourceLocation.parse("mypack:vein"), 100);
        r.sequence = seq.id();
        for (final var d : seq.steps()) r.steps.add(new Rec.Step(d.id(), d.typeId()));
        return r;
    }

    private static void pass(final Rec r, final int step, final double score) {
        r.steps.get(step).state = StepState.PASSED;
        r.steps.get(step).score = Double.isNaN(score) ? OptionalDouble.empty() : OptionalDouble.of(score);
    }

    private static final Map<String, Double> CUT = Map.of("spikes", 1.0, "trace", 1.0);

    @Test
    void cutIsTheSpikesAndTheTraceTogetherAndTheSpikesAloneWithNoWeb() {
        final SequenceFile seq = load(vein("", CLOCK), new ArrayList<>()).orElseThrow();
        final Rec r = rec(seq);
        pass(r, 1, 0.8);
        pass(r, 2, 0.4);
        assertEquals(0.6, Engine.weighted(r, seq, CUT), 1e-12);
        pass(r, 2, Double.NaN);
        assertEquals(0.8, Engine.weighted(r, seq, CUT), 1e-12, "a trace passed without a score is left out");
        assertTrue(Double.isNaN(Engine.weighted(r, seq, Map.of("trace", 1.0))), "nothing left to score by");
        // control: a step that failed, or never ran, counts 0 as before
        r.steps.get(2).state = StepState.FAILED;
        assertEquals(0.4, Engine.weighted(r, seq, CUT), 1e-12);
    }

    @Test
    void aClockRunOutCostsWhatItNamesAndNothingElse() {
        final SequenceFile seq = load(vein("", CLOCK), new ArrayList<>()).orElseThrow();
        final Rec r = rec(seq);
        pass(r, 0, 0.9);
        pass(r, 1, 0.8);
        pass(r, 2, 0.4);
        r.clockOut = true;
        assertEquals(0, Engine.weighted(r, seq, CUT), 1e-12);
        pass(r, 2, Double.NaN);
        assertEquals(0, Engine.weighted(r, seq, CUT), 1e-12, "unscored or not");
        assertEquals(0.9, Engine.weighted(r, seq, Map.of("mark", 1.0)), 1e-12, "a step it does not name keeps its score");
        r.clockOut = false;
        pass(r, 2, 0.4);
        assertEquals(0.6, Engine.weighted(r, seq, CUT), 1e-12, "control");
    }

    @Test
    void theClockIsKeptInTheRecord() {
        final Rec r = rec(load(vein("", CLOCK), new ArrayList<>()).orElseThrow());
        r.clock = OptionalLong.of(1234);
        Rec back = Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE);
        assertEquals(OptionalLong.of(1234), back.clock);
        assertFalse(back.clockOut);
        r.clock = OptionalLong.empty();
        r.clockOut = true;
        back = Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE);
        assertTrue(back.clock.isEmpty());
        assertTrue(back.clockOut);
        assertFalse(rec(load(vein("", ""), new ArrayList<>()).orElseThrow()).save(NbtOps.INSTANCE).contains("clock"), "a record with no clock is stored as before");
    }
}
