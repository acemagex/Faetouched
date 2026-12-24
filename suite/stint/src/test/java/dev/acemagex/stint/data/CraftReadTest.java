package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.data.Defs.InputDef;
import dev.acemagex.stint.data.Defs.ResultDef;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.TargetFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Reading what a craft needs (0.14.0): a list of inputs, results, and a target's own session limits. */
class CraftReadTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final ResourceLocation T = ResourceLocation.parse("mypack:target");
    private static final String PLAIN = "{ \"id\": \"a\", \"type\": \"test:plain\" }";
    /** Knows every item but {@code mypack:gone}. */
    private static final Readers.Env ENV = new Readers.Env(TestEnv.ENV.rules(), TestEnv.ENV.types(), TestEnv.ENV.targets(), id -> !id.getPath().equals("gone"));

    private static String sequence(final String steps, final String rest) {
        return "{ \"format\": 1, \"steps\": [ " + steps + " ]" + rest + " }";
    }

    private static String input(final String input) {
        return sequence("{ \"id\": \"a\", \"type\": \"test:plain\", \"input\": " + input + " }", "");
    }

    private static SequenceFile good(final String text) {
        final List<String> log = new ArrayList<>();
        final StintData d = StintData.readAll(Map.of(), Map.of(S, TestEnv.json(text)), ENV, log::add);
        assertEquals(List.of(), log);
        return d.sequence(S).orElseThrow();
    }

    private static void bad(final String text, final String why) {
        final List<String> log = new ArrayList<>();
        assertTrue(StintData.readAll(Map.of(), Map.of(S, TestEnv.json(text)), ENV, log::add).sequence(S).isEmpty(), text);
        assertTrue(log.get(0).contains(why), log.toString());
    }

    @Test
    void aStepTakesOneInputOrAList() {
        assertEquals(1, good(input("{ \"item\": \"minecraft:stick\", \"count\": 1 }")).steps().get(0).inputs().size());
        final List<InputDef> two = good(input("[ { \"item\": \"#minecraft:planks\", \"count\": 2, \"name\": \"wood\" }, { \"item\": \"minecraft:stick\", \"count\": 1 } ]")).steps().get(0).inputs();
        assertEquals(List.of(Optional.of("wood"), Optional.empty()), two.stream().map(InputDef::name).toList());
        bad(input("[]"), "1 to 8");
        final String one = "{ \"item\": \"minecraft:stick\", \"count\": 1 }";
        good(input("[ " + String.join(", ", java.util.Collections.nCopies(8, one)) + " ]"));
        bad(input("[ " + String.join(", ", java.util.Collections.nCopies(9, one)) + " ]"), "1 to 8");
        bad(input("{ \"item\": \"minecraft:stick\", \"count\": 1, \"name\": \"My Wood\" }"), "\"name\" is");
    }

    @Test
    void aSetPropsStepTakesOneInput() {
        final String props = "{ \"id\": \"mark\", \"type\": \"stint:mark\" }, { \"id\": \"p\", \"type\": \"stint:set_props\", \"input\": INPUT, \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" } } }";
        final String one = "{ \"item\": \"minecraft:stick\", \"count\": 1 }";
        good(sequence(props.replace("INPUT", one), ""));
        good(sequence(props.replace("INPUT", "[ " + one + " ]"), ""));
        bad(sequence(props.replace("INPUT", "[ " + one + ", " + one + " ]"), ""), "takes one input");
    }

    @Test
    void resultsAreRead() {
        assertEquals(List.of(), good(sequence(PLAIN, "")).results());
        final List<ResultDef> r = good(sequence(PLAIN, ", \"results\": [ { \"id\": \"minecraft:bow\", \"name\": \"bow\" }, { \"id\": \"minecraft:stick\", \"count\": 3 } ]")).results();
        assertEquals(List.of(new ResultDef(ResourceLocation.parse("minecraft:bow"), 1, Optional.of("bow")), new ResultDef(ResourceLocation.parse("minecraft:stick"), 3, Optional.empty())), r);
        bad(sequence(PLAIN, ", \"results\": []"), "1 to 8");
        bad(sequence(PLAIN, ", \"results\": [ { \"id\": \"mypack:gone\" } ]"), "there is no item");
        bad(sequence(PLAIN, ", \"results\": [ { \"id\": \"minecraft:bow\", \"count\": 65 } ]"), "1 to 64");
        bad(sequence(PLAIN, ", \"results\": [ { \"id\": \"minecraft:bow\", \"item\": 1 } ]"), "no key");
    }

    @Test
    void aNameIsOneInputsOrOneResults() {
        final String in = "{ \"item\": \"minecraft:stick\", \"count\": 1, \"name\": \"wood\" }";
        bad(input("[ " + in + ", " + in + " ]"), "two inputs");
        final String step = "{ \"id\": \"a\", \"type\": \"test:plain\", \"input\": " + in + " }";
        bad(sequence(step, ", \"results\": [ { \"id\": \"minecraft:bow\", \"name\": \"wood\" } ]"), "of an input");
        bad(sequence(PLAIN, ", \"results\": [ { \"id\": \"minecraft:bow\", \"name\": \"b\" }, { \"id\": \"minecraft:bow\", \"name\": \"b\" } ]"), "another result");
    }

    /** 0.19.0: rules read what a workpiece was placed from by it. */
    @Test
    void nothingIsNamedPlaced() {
        bad(input("{ \"item\": \"minecraft:stick\", \"count\": 1, \"name\": \"placed_from\" }"), "what a workpiece was placed from");
        bad(sequence(PLAIN, ", \"results\": [ { \"id\": \"minecraft:bow\", \"name\": \"placed_from\" } ]"), "what a workpiece was placed from");
        good(input("{ \"item\": \"minecraft:stick\", \"count\": 1, \"name\": \"placed_log\" }"));
    }

    @Test
    void resultsAndAFinishAreRefused() {
        final String steps = "{ \"id\": \"mark\", \"type\": \"stint:mark\" }, { \"id\": \"p\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"count\": 2 } },"
                + " { \"id\": \"t\", \"type\": \"stint:trace\", \"settings\": { \"path\": { \"type\": \"stint:web\", \"along\": \"p\" } } }";
        good(sequence(steps, ", \"finish\": { \"along\": \"t\" }"));
        bad(sequence(steps, ", \"finish\": { \"along\": \"t\" }, \"results\": [ { \"id\": \"minecraft:bow\" } ]"), "do not go together");
    }

    // ---- a target's session ------------------------------------------------------------------------------------------

    private static Optional<TargetFile> target(final String session, final String step, final String kind, final List<String> log) {
        final String file = "{ \"format\": 1, \"kind\": \"" + kind + "\", \"floor\": \"none\", \"sequence\": \"mypack:seq\"" + session + " }";
        return StintData.readAll(Map.of(T, TestEnv.json(file)), Map.of(S, TestEnv.json(sequence(step, ""))), ENV, log::add).target(T);
    }

    @Test
    void aTargetSetsItsOwnSessionLimits() {
        final List<String> log = new ArrayList<>();
        assertEquals(Defs.SessionDef.DEFAULT, target("", PLAIN, "block", log).orElseThrow().session());
        assertEquals(new Defs.SessionDef(OptionalInt.of(6000), OptionalDouble.of(12.5)), target(", \"session\": { \"idle_ticks\": 6000, \"max_distance\": 12.5 }", PLAIN, "block", log).orElseThrow().session());
        assertEquals(List.of(), log);
        for (final String wrong : List.of("{}", "7", "{ \"idle_ticks\": 0 }", "{ \"idle_ticks\": 1.5 }", "{ \"idle_ticks\": 72001 }", "{ \"max_distance\": -1 }", "{ \"max_distance\": 65 }", "{ \"reach\": 3 }")) {
            assertTrue(target(", \"session\": " + wrong, PLAIN, "block", log).isEmpty(), wrong);
        }
    }

    @Test
    void aLiveSessionHasNoIdleTime() {
        final String live = "{ \"id\": \"s\", \"type\": \"stint:live_session\", \"length\": 100 }";
        final List<String> log = new ArrayList<>();
        assertTrue(target(", \"session\": { \"max_distance\": 12 }", live, "zone", log).isPresent(), log.toString());
        assertTrue(target(", \"session\": { \"idle_ticks\": 100 }", live, "zone", log).isEmpty());
        assertTrue(log.get(0).contains("no idle time"), log.toString());
    }
}
