package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepSettings;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.7.0 (docs/data-formats-carving-and-patterns.md): {@code stint:carve}'s settings read and refused at load, its state's saved form. */
class CarveDataTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    private static DataResult<CarveStep.Settings> read(final String json) {
        return new CarveStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "carve"));
    }

    private static CarveStep.Settings ok(final String json) {
        final DataResult<CarveStep.Settings> r = read(json);
        assertTrue(r.error().isEmpty(), () -> json + " was refused: " + r.error().map(e -> e.message()).orElse(""));
        return r.result().orElseThrow();
    }

    private static void refused(final String why, final String json) {
        assertTrue(read(json).error().isPresent(), why + ": " + json);
    }

    @Test
    void resolutionSixteenReadsBoxesAndALook() {
        final CarveStep.Settings s = ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [[7, 1, 7, 9, 14, 9], [6, 14, 6, 10, 15, 10]] },"
                + " \"look\": { \"side\": \"minecraft:block/stripped_oak_log\", \"end\": \"minecraft:block/stripped_oak_log_top\", \"guide_colour\": 4293439552 } }");
        assertEquals(16, s.resolution());
        assertEquals(2, s.boxes().size());
        assertArrayEquals(new int[] {7, 1, 7, 9, 14, 9}, s.boxes().get(0));
        assertArrayEquals(new int[] {6, 14, 6, 10, 15, 10}, s.boxes().get(1));
        assertTrue(s.guideBlock().isEmpty() && s.guideTag().isEmpty());
        assertEquals(ResourceLocation.parse("minecraft:block/stripped_oak_log"), s.look().side());
        assertEquals(ResourceLocation.parse("minecraft:block/stripped_oak_log_top"), s.look().end());
        assertEquals((int) 4293439552L, s.look().guideArgb(), "a colour is a number: unsigned 4293439552 is the signed int");
    }

    @Test
    void aSignedColourAndNoLookReadToo() {
        assertEquals(-1, ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] }, \"look\": { \"guide_colour\": -1 } }").look().guideArgb());
        assertEquals(CarveStep.Look.DEFAULT, ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 16, 16, 16]] } }").look());
    }

    @Test
    void resolutionOneReadsGuideBlocksAsAnIdAndATag() {
        final CarveStep.Settings id = ok("{ \"resolution\": 1, \"guide\": { \"blocks\": \"minecraft:gold_block\" } }");
        assertEquals(1, id.resolution());
        assertEquals(ResourceLocation.parse("minecraft:gold_block"), id.guideBlock().orElseThrow());
        assertTrue(id.guideTag().isEmpty() && id.boxes().isEmpty());
        final CarveStep.Settings tag = ok("{ \"resolution\": 1, \"guide\": { \"blocks\": \"#minecraft:logs\" } }");
        assertTrue(tag.guideBlock().isEmpty());
        assertEquals(ResourceLocation.parse("minecraft:logs"), tag.guideTag().orElseThrow().location());
        final CarveStep.Settings both = ok("{ \"resolution\": 1, \"guide\": { \"boxes\": [[0, 0, 0, 64, 64, 64]], \"blocks\": \"minecraft:gold_block\" } }");
        assertEquals(1, both.boxes().size(), "a union of the two");
        assertTrue(both.guideBlock().isPresent());
    }

    @Test
    void aPatternIsAGuideByItselfAndOnlyOfAWorkpiece() {
        final CarveStep.Settings named = ok("{ \"resolution\": 16, \"guide\": { \"pattern\": \"mypack:staves/ember\" } }");
        assertEquals(ResourceLocation.parse("mypack:staves/ember"), named.pattern().orElseThrow());
        assertTrue(named.patterned() && !named.ofWorkpiece() && named.boxes().isEmpty());
        final CarveStep.Settings own = ok("{ \"resolution\": 16, \"guide\": { \"workpiece\": true } }");
        assertTrue(own.patterned() && own.ofWorkpiece() && own.pattern().isEmpty());
        assertTrue(!ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] } }").patterned());
        refused("beside boxes", "{ \"resolution\": 16, \"guide\": { \"pattern\": \"a:b\", \"boxes\": [[0, 0, 0, 1, 1, 1]] } }");
        refused("both ways at once", "{ \"resolution\": 16, \"guide\": { \"pattern\": \"a:b\", \"workpiece\": true } }");
        refused("at resolution 1", "{ \"resolution\": 1, \"guide\": { \"pattern\": \"a:b\" } }");
        refused("no ID", "{ \"resolution\": 16, \"guide\": { \"pattern\": 7 } }");
        refused("false says nothing", "{ \"resolution\": 16, \"guide\": { \"workpiece\": false } }");
    }

    @Test
    void thePatternsCellsAreKeptInTheStepsState() {
        final dev.acemagex.heddle.api.CellGrid g = dev.acemagex.heddle.api.CellGrid.full(16, 16, 32, 16);
        g.remove(it.unimi.dsi.fastutil.ints.IntList.of(5, 8000));
        final CarveStep.State st = new CarveStep.State(7, 3, 0, 2, 0, java.util.List.of(), java.util.List.of(), java.util.Optional.of(g.mask()));
        final var tag = CarveStep.State.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, st).getOrThrow();
        assertEquals(st, CarveStep.State.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow());
        assertEquals(st.guide(), st.with(7, 1, 3, 0).guide(), "a chip keeps them");
    }

    @Test
    void theBoxBoundIsASideOfTheGridAtEachResolution() {
        ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 16, 16, 16]] } }");
        refused("hi past 16 at resolution 16", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 17, 1, 1]] } }");
        ok("{ \"resolution\": 1, \"guide\": { \"boxes\": [[0, 0, 0, 64, 1, 1]] } }");
        refused("hi past 64 at resolution 1", "{ \"resolution\": 1, \"guide\": { \"boxes\": [[0, 0, 0, 65, 1, 1]] } }");
    }

    @Test
    void thirtyTwoBoxesAreTheMost() {
        refused("33 boxes", "{ \"resolution\": 16, \"guide\": { \"boxes\": [" + boxes(33) + "] } }");
        ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [" + boxes(32) + "] } }");
    }

    private static String boxes(final int n) {
        final StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append(i == 0 ? "" : ", ").append("[0, 0, 0, 1, 1, 1]");
        return b.toString();
    }

    @Test
    void theRequiredKeysAndTheResolutionAreChecked() {
        refused("no resolution", "{ \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] } }");
        refused("resolution 8", "{ \"resolution\": 8, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] } }");
        refused("resolution a string", "{ \"resolution\": \"16\", \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] } }");
        refused("no guide", "{ \"resolution\": 16 }");
        refused("a guide with neither key", "{ \"resolution\": 16, \"guide\": { } }");
        refused("a guide that is not an object", "{ \"resolution\": 16, \"guide\": [[0, 0, 0, 1, 1, 1]] }");
    }

    @Test
    void unknownKeysAreRefusedAtEveryLevel() {
        refused("top level", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] }, \"colour\": 1 }");
        refused("in guide", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]], \"tag\": \"x:y\" } }");
        refused("in look", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] }, \"look\": { \"top\": \"minecraft:block/stone\" } }");
    }

    @Test
    void blocksBelongToResolutionOneAndLookToSixteen() {
        refused("blocks at 16", "{ \"resolution\": 16, \"guide\": { \"blocks\": \"minecraft:gold_block\" } }");
        refused("look at 1", "{ \"resolution\": 1, \"guide\": { \"blocks\": \"minecraft:gold_block\" }, \"look\": { \"guide_colour\": 1 } }");
        refused("blocks that is no ID", "{ \"resolution\": 1, \"guide\": { \"blocks\": \"Not An ID\" } }");
        refused("blocks that is a list", "{ \"resolution\": 1, \"guide\": { \"blocks\": [\"minecraft:gold_block\"] } }");
    }

    @Test
    void aBadBoxIsRefused() {
        refused("5 numbers", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1]] } }");
        refused("7 numbers", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1, 1]] } }");
        refused("a fractional number", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1.5, 1, 1]] } }");
        refused("lo equal to hi", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[4, 0, 0, 4, 1, 1]] } }");
        refused("lo above hi", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 5, 0, 1, 4, 1]] } }");
        refused("a negative lo", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[-1, 0, 0, 1, 1, 1]] } }");
        refused("a string in a box", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, \"1\", 1, 1]] } }");
        refused("a box that is no list", "{ \"resolution\": 16, \"guide\": { \"boxes\": [5] } }");
    }

    @Test
    void aCarveStepOffersCountAsMissedEndWithScoreAndFailStint() {
        final CarveStep step = new CarveStep();
        assertTrue(step.offers().contains(OnFail.FAIL_STINT));
        assertTrue(step.offers().contains(OnFail.COUNT_AS_MISSED) && step.offers().contains(OnFail.END_WITH_SCORE));
        assertEquals(3, step.offers().size());
    }

    @Test
    void theStateRoundTripsThroughItsCodec() {
        final CarveStep.State s = new CarveStep.State(0x1234_5678_9ABC_DEF0L, 42, 3, 17, 0x8000_0000_0000_0005L,
                List.of(1L, -2L, 99L), List.of("minecraft:gold_block", "minecraft:oak_log", "minecraft:stone"), java.util.Optional.empty());
        final Tag saved = CarveStep.State.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow();
        assertEquals(s, CarveStep.State.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        final CarveStep.State none = CarveStep.State.CODEC.parse(JsonOps.INSTANCE, TestEnv.json("{}")).getOrThrow();
        assertEquals(CarveStep.State.NONE, none, "every key is optional: an empty form reads as none");
    }

    @Test
    void theGuidesColourReadsInEitherSpellingAndNotInBoth() {
        assertEquals(5, ok("{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] }, \"look\": { \"guide_color\": 5 } }").look().guideArgb());
        refused("both", "{ \"resolution\": 16, \"guide\": { \"boxes\": [[0, 0, 0, 1, 1, 1]] }, \"look\": { \"guide_color\": 5, \"guide_colour\": 5 } }");
    }
}
