package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.mojang.serialization.Dynamic;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.net.Summary;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Stint 0.3.0's data: recall's and set_props' new settings at load, set_props' state moving to format 2, and the shown data and summary at their bounds. */
class Vein03Test {

    private static final ResourceLocation T = ResourceLocation.parse("mypack:vein");
    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final String ORE = "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\" }";
    private static final String SPIKES_EACH = "{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"input\": { \"item\": \"mypack:spike\", \"count\": 3, \"returns\": \"on_complete\" }, "
            + "\"settings\": { \"prop\": { \"model\": \"test:heddle_prop/spike\" }, \"draw\": \"each\", \"take_back\": false, \"min_count\": 3, \"placement\": \"lenient\", \"score\": \"accuracy\" } }";

    private static StintData load(final String sequence, final List<String> log) {
        final Map<ResourceLocation, JsonElement> t = Map.of(T, TestEnv.json(ORE));
        return StintData.readAll(t, Map.of(S, TestEnv.json(sequence)), TestEnv.ENV, log::add);
    }

    private static String seq(final String... steps) {
        return "{ \"format\": 1, \"steps\": [ { \"id\": \"mark\", \"type\": \"stint:mark\" }, " + String.join(", ", steps) + " ] }";
    }

    @Test
    void bothTiersOfTheSecondPassLoadOnOre() {
        final List<String> log = new ArrayList<>();
        final StintData one = load(seq("{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"from\": \"faces\", \"length\": 5 } }"), log);
        assertEquals(List.of(), log);
        assertTrue(one.target(T).isPresent());
        final StintData two = load(seq(SPIKES_EACH,
                "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"from\": \"notches\", \"along\": \"spikes\", \"length\": 6, \"radius\": 0.3 } }",
                "{ \"id\": \"drive\", \"type\": \"stint:drive\", \"settings\": { \"props\": \"spikes\" } }"), log);
        assertEquals(List.of(), log);
        assertTrue(two.target(T).isPresent(), "the floor holds: recall offers no fail_stint");
    }

    @Test
    void recallsSettingsAreCheckedAtLoad() {
        final String[] refused = {
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"from\": \"faces\" } }",                                  // no length
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"from\": \"notches\", \"length\": 4 } }",                 // notches with no along
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"radius\": 2 } }",                       // radius past 1
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"on_miss\": \"retry\" } }",              // an unknown miss
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"optional\": true, \"settings\": { \"length\": 4 } }, { \"id\": \"m2\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4 } }",
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"from\": \"notches\", \"along\": \"mark\", \"length\": 4 } }", // along not set_props
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"gap_ticks\": 0 } }",                    // a repeat would read as one flash
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"lead_ticks\": 100, \"flash_ticks\": 20, \"gap_ticks\": 12 } }", // 612 ticks: past 600
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"texture\": \"mypack:" + "a".repeat(58) + "\" } }", // 65 characters
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"loop\": true, \"loop_gap_ticks\": 201 } }",   // 0.4.0: a pause past 200
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"loop\": \"yes\" } }",                       // loop is a boolean
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"loop\": true, \"loop_gap_ticks\": 1 } }",     // a pause under 2: two flashes read as one
        };
        for (final String step : refused) {
            final List<String> log = new ArrayList<>();
            assertTrue(load(seq(step), log).sequence(S).isEmpty(), "refused: " + step);
        }
        // set_props: a minimum count with an input drawn all at begin is refused; drawn each, it loads (the control)
        final List<String> refusedLog = new ArrayList<>();
        assertTrue(load(seq(SPIKES_EACH.replace("\"draw\": \"each\", ", "")), refusedLog).sequence(S).isEmpty(), "min_count with draw at begin");
        assertTrue(refusedLog.toString().contains("min_count"), refusedLog.toString());
        final List<String> eachLog = new ArrayList<>();
        assertTrue(load(seq(SPIKES_EACH), eachLog).sequence(S).isPresent(), eachLog.toString());
        // set_props drawing each with nothing to draw is refused (it could never begin); with an input it loads (above)
        final List<String> noInputLog = new ArrayList<>();
        assertTrue(load(seq("{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"test:heddle_prop/spike\" }, \"count\": 3, \"draw\": \"each\" } }"), noInputLog)
                .sequence(S).isEmpty(), "draw each, no input");
        assertTrue(noInputLog.toString().contains("names an input to draw"), noInputLog.toString());
        // colours: an opaque colour written as its unsigned value loads, as its signed value does; a fraction is refused
        for (final String c : new String[] {"4294967295", "4292915264", "-2031552"}) {
            final List<String> cLog = new ArrayList<>();
            assertTrue(load(seq("{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"hit_colour\": " + c + " } }"), cLog).sequence(S).isPresent(), c + " " + cLog);
        }
        for (final String c : new String[] {"4294967296", "1.5", "-2147483649"}) {
            final List<String> cLog = new ArrayList<>();
            assertTrue(load(seq("{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"colour\": " + c + " } }"), cLog).sequence(S).isEmpty(), "refused colour " + c);
        }
        // controls at each bound just inside: 600 ticks of showing, a 64-character texture, a gap of 2
        for (final String ok : new String[] {
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"lead_ticks\": 88, \"flash_ticks\": 20, \"gap_ticks\": 12 } }",
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"gap_ticks\": 2, \"texture\": \"mypack:" + "a".repeat(57) + "\" } }",
            "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4, \"loop\": true, \"loop_gap_ticks\": 200 } }"}) {
            final List<String> okLog = new ArrayList<>();
            assertTrue(load(seq(ok), okLog).sequence(S).isPresent(), ok + " " + okLog);
        }
        // control: the plainest recall loads
        final List<String> log = new ArrayList<>();
        assertTrue(load(seq("{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4 } }"), log).sequence(S).isPresent(), log.toString());
    }

    @Test
    void aTargetOnTheMemoryStepIsNamedAsDeprecated() {
        final String recall = "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4 } }";
        final StintData on = load(seq(recall), new ArrayList<>());
        assertTrue(on.target(T).isPresent(), "it still loads and plays");
        assertEquals(1, on.deprecated().size());
        assertTrue(on.deprecated().get(0).contains("mypack:vein") && on.deprecated().get(0).contains("mypack:seq"), on.deprecated().toString());
        assertEquals(List.of(), load(seq(SPIKES_EACH), new ArrayList<>()).deprecated());
        // kept for stints already begun, named by no target: nothing to say
        assertEquals(List.of(), StintData.readAll(Map.of(), Map.of(S, TestEnv.json(seq(recall))), TestEnv.ENV, m -> { }).deprecated());
    }

    @Test
    void recallsLoopIsOffByDefault() {
        // 0.4.0: a recall with no loop settings plays its showing once, as 0.3.x's did
        final RecallStep type = new RecallStep();
        final RecallStep.Settings plain = type.settings(new StepSettings(TestEnv.json("{ \"length\": 4 }"), TestEnv.RULES, S, "memory")).getOrThrow();
        assertFalse(plain.loop());
        assertEquals(RecallStep.DEFAULT_LOOP_GAP, plain.loopGap());
        final RecallStep.Settings looping = type.settings(new StepSettings(TestEnv.json("{ \"length\": 4, \"loop\": true }"), TestEnv.RULES, S, "memory")).getOrThrow();
        assertTrue(looping.loop());
        assertEquals(40, looping.loopGap(), "two seconds between passes by default");
        assertEquals(RecallStep.MIN_LOOP_GAP, type.settings(new StepSettings(TestEnv.json("{ \"length\": 4, \"loop\": true, \"loop_gap_ticks\": 2 }"), TestEnv.RULES, S, "memory")).getOrThrow().loopGap());
        // a state with no pause (any 0.3.x state) plays once
        assertEquals(-1, RecallState.of(new CompoundTag()).loopGap());
    }

    @Test
    void setPropsNewSettingsDefaultToZeroPointTwo() {
        final SetProps type = new SetProps();
        final StepSettings plain = new StepSettings(TestEnv.json("{ \"prop\": { \"model\": \"test:heddle_prop/spike\" }, \"count\": 3 }"), TestEnv.RULES, S, "spikes");
        final SetProps.Settings s = type.settings(plain).getOrThrow();
        assertFalse(s.drawEach());
        assertTrue(s.takeBack());
        assertEquals(0, s.minCount());
        assertFalse(s.lenient());
        assertFalse(s.accuracy());
        assertFalse(type.drawsInputsItself(s), "0.2.0's data: Stint draws the inputs at begin");
        final StepSettings each = new StepSettings(TestEnv.json(SPIKES_EACH.substring(SPIKES_EACH.indexOf("\"settings\": ") + 12, SPIKES_EACH.length() - 2)), TestEnv.RULES, S, "spikes");
        final SetProps.Settings e = type.settings(each).getOrThrow();
        assertTrue(e.drawEach() && !e.takeBack() && e.minCount() == 3 && e.lenient() && e.accuracy());
        assertTrue(type.drawsInputsItself(e), "draw each: the step draws one as each prop is set");
        assertTrue(type.settings(new StepSettings(TestEnv.json("{ \"prop\": { \"model\": \"test:heddle_prop/spike\" }, \"draw\": \"some\" }"), TestEnv.RULES, S, "spikes")).error().isPresent());
    }

    @Test
    void aFormatOneSetPropsStateReadsUnderFormatTwo() {
        final CompoundTag old = new CompoundTag();
        old.putInt("count", 3);
        old.putInt("set", 1);
        final var f = new SetProps().state();
        assertEquals(2, f.format());
        final Dynamic<?> lifted = f.migration(1).apply(new Dynamic<>(NbtOps.INSTANCE, old));
        final SetProps.State st = f.codec().parse(lifted).getOrThrow();
        assertEquals(3, st.count());
        assertEquals(1, st.set());
        assertTrue(st.ideals().isEmpty() && st.accuracy().isEmpty());
    }

    private static CompoundTag recallAtBounds() {
        final List<Anchor.Face> seq = new ArrayList<>();
        for (int i = 0; i < RecallStep.MAX_LENGTH; i++) seq.add(new Anchor.Face(new BlockPos(30_000_000 - i, 319, -30_000_000), Direction.UP, 0.123F, 0.987F));
        final CompoundTag t = new CompoundTag();
        RecallState.writeFaces(t, "seq", seq);
        RecallState.writeFaces(t, "ans", seq);
        t.putByteArray("right", new byte[RecallStep.MAX_LENGTH]);
        t.putString("judge", "point");
        t.putLong("show", Long.MAX_VALUE / 2);
        t.putInt("flash", 40);
        t.putInt("gap", 40);
        t.putInt("lead", 100);
        t.putInt("replays_left", 3);
        t.putDouble("radius", 1);
        t.putString("on_miss", "continue");
        final List<Anchor.Face> pts = new ArrayList<>();
        for (int i = 0; i < Web.MAX_POINTS; i++) pts.add(new Anchor.Face(new BlockPos(30_000_000 - i, 319, -30_000_000), Direction.UP, 0.5F, 0.5F));
        final List<Float> notches = new ArrayList<>();
        for (int i = 0; i < Web.MAX_NOTCHES; i++) notches.add(i * 1.5F);
        final CompoundTag w = new CompoundTag();
        new Web(pts, notches).write(w);
        t.put("web", w);
        t.putBoolean("seen", true);
        // the IDs at their bound of 64 characters
        t.putString("texture", id64());
        t.putInt("colour", -1);
        t.putInt("hit_colour", -1);
        t.putInt("miss_colour", -1);
        t.putString("sound", id64());
        t.putInt("loop_gap", RecallStep.MAX_LOOP_GAP);  // 0.4.0: a looping showing keeps its pause
        t.putInt("outline_colour", -1);                 // 0.5.0: the flash's outline
        t.putString("outline_width", "medium");
        t.putBoolean("outline_through", true);
        // 0.6.0: every look a client draws, each written (the answer note is the server's and is not shown)
        RecallStep.putLooks(t, new RecallStep.Looks(0.5F, Optional.empty(), Optional.of(new RecallStep.Fade(1F, 8F)), true,
                Optional.of(new RecallStep.Highlight(-1, 60)), Optional.of(new RecallStep.Dots(-1, 0.5F)), true));
        return t;
    }

    private static String id64() {
        final String id = "mypack:" + "a".repeat(RecallStep.MAX_ID - "mypack:".length());
        assertEquals(RecallStep.MAX_ID, id.length());
        return id;
    }

    @Test
    void recallsShownDataFitsAndTheTierTwoSummaryDropsNothing() throws java.io.IOException {
        final int recall = VeinDataTest.nbt(recallAtBounds());
        System.out.println("Vein03Test: recall's shown data at its bounds: " + recall + " bytes of " + Summary.MAX_SHOWN);
        assertTrue(recall <= Summary.MAX_SHOWN, "recall at its bounds: " + recall);
        // control: the measure sees the bounds (the web of 63 notches and the 64-character IDs are most of it), so a
        // recall a little larger, here a third 64-character ID, is measured larger, and one web more would not fit
        final CompoundTag more = recallAtBounds();
        more.putString("extra", id64());
        assertTrue(VeinDataTest.nbt(more) > recall);
        final CompoundTag twoWebs = recallAtBounds();
        twoWebs.put("web2", twoWebs.getCompound("web").copy());
        assertTrue(VeinDataTest.nbt(twoWebs) > Summary.MAX_SHOWN, "control: a second web is past the bound");
        final RecallState back = RecallState.of(recallAtBounds());
        assertEquals(RecallStep.MAX_LENGTH, back.seq().size());
        assertEquals(RecallStep.MAX_LOOP_GAP, back.loopGap(), "0.4.0: the pause read back");
        assertTrue(back.web().isPresent());
        // the tier-2 summary at every bound: 64 members, set_props at 8 props with its ideals and accuracy, a recall at its bounds, a drive
        final CompoundTag spikes = new CompoundTag();
        spikes.putInt("count", 8);
        final List<Long> members = new ArrayList<>();
        for (int i = 0; i < Summary.MAX_MEMBERS; i++) members.add(Long.MAX_VALUE - i);
        final List<Summary.StepLine> steps = List.of(
                new Summary.StepLine("mark", ResourceLocation.parse("stint:mark"), StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.empty()),
                new Summary.StepLine("spikes", SetProps.ID, StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.of(VeinDataTest.setPropsShownForTest(true))),
                new Summary.StepLine("memory", RecallStep.ID, StepState.PENDING, OptionalDouble.empty(), OptionalLong.empty(), Optional.of(recallAtBounds())),
                new Summary.StepLine("drive", Drive.ID, StepState.PENDING, OptionalDouble.empty(), OptionalLong.empty(), Optional.empty()));
        final TargetIdentity id = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse("minecraft:overworld")), new TargetId.AtBlock(new BlockPos(30_000_000, -64, -30_000_000)));
        final Summary sum = new Summary(id, ResourceLocation.parse("faetouched:vein/deepslate_tin"), Optional.of(ResourceLocation.parse("faetouched:vein/tier2")), false,
                steps, Map.of("richness", 100.0), List.of(new Summary.PreviewLine("stint.number.richness", 100)), members, Optional.empty(),
                Optional.of(Reveal.Look.tint(0x3840D8C8)), false);   // 0.5.0: the tint's colour, as the pack's tier-2 target asks
        final List<String> dropped = new ArrayList<>();
        sum.fit(dropped::add);
        System.out.println("Vein03Test: the tier-2 summary at its bounds: " + sum.bytes() + " bytes");
        assertEquals(List.of(), dropped, "nothing dropped at " + sum.bytes() + " bytes");
    }
}
