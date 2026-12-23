package dev.acemagex.stint.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.data.Defs.FinishDef;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.11.0 (docs/api-sketch-0.11.md, section 4): a sequence's {@code finish} read at load, and what it is refused beside. */
class FinishReadTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final ResourceLocation T = ResourceLocation.parse("mypack:target");

    private static String targetOf(final String kind) {
        return "{ \"format\": 1, \"kind\": \"" + kind + "\", \"floor\": \"none\", \"sequence\": \"mypack:seq\" }";
    }

    /** The veins' order with the web chiselled (or another step in its place), and the sequence's other keys as given. */
    private static String vein(final String line, final String more) {
        return "{ \"format\": 1, \"steps\": [ { \"id\": \"mark\", \"type\": \"stint:mark\" },"
                + " { \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"count\": 3 } },"
                + " { \"id\": \"line\", \"type\": \"" + line + "\", \"settings\": { \"path\": { \"type\": \"stint:web\", \"along\": \"spikes\" } } },"
                + " { \"id\": \"hammer\", \"type\": \"stint:hammer\", \"settings\": { \"props\": \"spikes\" } } ]" + more + " }";
    }

    private static String finish(final String keys) {
        return ", \"finish\": { " + keys + " }";
    }

    private static Optional<FinishDef> load(final String json) {
        final List<String> log = new ArrayList<>();
        return StintData.readAll(Map.of(), Map.<ResourceLocation, JsonElement>of(S, TestEnv.json(json)), TestEnv.ENV, log::add).sequence(S)
                .orElseThrow(() -> new AssertionError(log.toString())).finish();
    }

    /** Refused, and for the reason given: a sequence refused for another one would pass a bare check. */
    private static void refused(final String reason, final String json) {
        final List<String> log = new ArrayList<>();
        assertTrue(StintData.readAll(Map.of(), Map.<ResourceLocation, JsonElement>of(S, TestEnv.json(json)), TestEnv.ENV, log::add).sequence(S).isEmpty(), reason + ": " + json);
        assertTrue(log.toString().contains(reason), "for \"" + reason + "\", not " + log);
    }

    @Test
    void aFinishIsReadWithItsDefaultsAlongAChiselOrATrace() {
        assertTrue(load(vein("stint:chisel", "")).isEmpty(), "no finish unless asked");
        for (final String line : List.of("stint:chisel", "stint:trace")) {
            assertEquals(Optional.of(new FinishDef("line", 40, 40, 0xFFFFE082, Optional.empty(), Optional.empty())), load(vein(line, finish("\"along\": \"line\""))), line);
        }
    }

    @Test
    void aFinishKeepsWhatItNames() {
        final FinishDef f = load(vein("stint:chisel", finish("\"along\": \"line\", \"light_ticks\": 0, \"pop_ticks\": 200, \"light_colour\": 4278190335,"
                + " \"pop_sound\": \"minecraft:item.mace.smash_ground\", \"effect\": \"mypack:split\""))).orElseThrow();
        assertEquals(new FinishDef("line", 0, 200, 0xFF0000FF, Optional.of(ResourceLocation.parse("minecraft:item.mace.smash_ground")),
                Optional.of(ResourceLocation.parse("mypack:split"))), f);
    }

    @Test
    void aFinishThatCannotWorkIsRefused() {
        refused("\"along\"", vein("stint:chisel", finish("\"light_ticks\": 40")));
        refused("\"along\"", vein("stint:chisel", finish("\"along\": \"pop\"")));
        refused("\"along\"", vein("stint:chisel", finish("\"along\": \"spikes\"")));
        refused("\"light_ticks\" is a whole number from 0 to 200", vein("stint:chisel", finish("\"along\": \"line\", \"light_ticks\": 201")));
        refused("\"light_ticks\" is a whole number from 0 to 200", vein("stint:chisel", finish("\"along\": \"line\", \"light_ticks\": -1")));
        refused("\"pop_ticks\" is a whole number from 1 to 200", vein("stint:chisel", finish("\"along\": \"line\", \"pop_ticks\": 0")));
        refused("\"pop_ticks\" is a whole number from 1 to 200", vein("stint:chisel", finish("\"along\": \"line\", \"pop_ticks\": 1.5")));
        refused("\"light_colour\"", vein("stint:chisel", finish("\"along\": \"line\", \"light_colour\": \"gold\"")));
        refused("\"pop_sound\" is an ID", vein("stint:chisel", finish("\"along\": \"line\", \"pop_sound\": 3")));
        refused("\"effect\" is an ID", vein("stint:chisel", finish("\"along\": \"line\", \"effect\": \"Not An ID\"")));
        refused("has no key \"speed\"", vein("stint:chisel", finish("\"along\": \"line\", \"speed\": 2")));
        refused("\"finish\" is an object", vein("stint:chisel", ", \"finish\": true"));
    }

    @Test
    void aFinishNeedsAHarvestOfItsOwn() {
        refused("\"harvest\" false", vein("stint:chisel", ", \"harvest\": false" + finish("\"along\": \"line\"")));
        refused("do not go together", vein("stint:chisel", ", \"hand_off\": \"mypack:next\"" + finish("\"along\": \"line\"")));
    }

    @Test
    void aZoneOrAnEntityNeverPlaysOne() {
        for (final String kind : List.of("zone", "entity")) {
            final List<String> log = new ArrayList<>();
            final StintData with = played(kind, finish("\"along\": \"line\""), log);
            assertTrue(with.sequence(S).isPresent(), "the sequence itself is sound: " + log);
            assertTrue(with.target(T).isEmpty(), "a finish never takes from " + kind);
            assertTrue(log.toString().contains("finish") && log.toString().contains("heddle:" + kind), log.toString());
            // control: the same target with the same order and no finish
            assertTrue(played(kind, "", log).target(T).isPresent(), log.toString());
        }
        assertTrue(played("block_blob", finish("\"along\": \"line\""), new ArrayList<>()).target(T).isPresent(), "a target made of blocks does");
    }

    private static StintData played(final String kind, final String more, final List<String> log) {
        return StintData.readAll(Map.<ResourceLocation, JsonElement>of(T, TestEnv.json(targetOf(kind))),
                Map.<ResourceLocation, JsonElement>of(S, TestEnv.json(vein("stint:chisel", more))), TestEnv.ENV, log::add);
    }

    @Test
    void theLightsColourReadsInEitherSpellingAndNotInBoth() {
        assertEquals(load(vein("stint:chisel", finish("\"along\": \"line\", \"light_colour\": 7"))), load(vein("stint:chisel", finish("\"along\": \"line\", \"light_color\": 7"))));
        refused("two spellings of one key", vein("stint:chisel", finish("\"along\": \"line\", \"light_colour\": 7, \"light_color\": 7")));
    }
}
