package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintProp;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.net.Summary;
import dev.acemagex.stint.record.PropStore;
import dev.acemagex.stint.record.Rec;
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
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

/** The three types' settings at load, the props in the record, and the tier-2 summary at its bounds (docs/api-sketch-0.2.md, sections 3, 4, 9.1). */
class VeinDataTest {

    private static final ResourceLocation T = ResourceLocation.parse("mypack:vein");
    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final String ORE = "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\" }";
    private static final String SPIKES = "{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"test:heddle_prop/spike\" }, \"count\": 3 } }";

    private static StintData load(final String sequence, final List<String> log) {
        final Map<ResourceLocation, JsonElement> t = Map.of(T, TestEnv.json(ORE));
        return StintData.readAll(t, Map.of(S, TestEnv.json(sequence)), TestEnv.ENV, log::add);
    }

    private static String seq(final String... steps) {
        return "{ \"format\": 1, \"steps\": [ { \"id\": \"mark\", \"type\": \"stint:mark\" }, " + String.join(", ", steps) + " ] }";
    }

    @Test
    void theTierTwoSequenceLoadsOnOre() {
        final List<String> log = new ArrayList<>();
        final StintData d = load(seq(SPIKES,
                "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"along\": \"spikes\", \"notches_per_gap\": 3 } }",
                "{ \"id\": \"drive\", \"type\": \"stint:drive\", \"settings\": { \"props\": \"spikes\", \"effect\": \"mypack:vein_split\" } }"), log);
        assertEquals(List.of(), log);
        assertTrue(d.target(T).isPresent(), "the floor holds: no fail_stint, no live session, harvest on");
    }

    @Test
    void theTierOneSequenceLoads() {
        final List<String> log = new ArrayList<>();
        load(seq("{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"period\": 10, \"window\": 2, \"count\": { \"type\": \"heddle:clamp\", \"value\": "
                + "{ \"type\": \"heddle:sum\", \"terms\": [ { \"type\": \"heddle:target_number\", \"name\": \"size\" }, 4 ] }, \"min\": 12, \"max\": 60 } } }"), log);
        assertEquals(List.of(), log);
    }

    @Test
    void settingsAreCheckedAtLoad() {
        final String[] refused = {
            // a beat with neither count nor along
            "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"period\": 10 } }",
            // a window not below half the period
            "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"count\": 12, \"period\": 10, \"window\": 5 } }",
            // a notch aim with no web
            "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"count\": 12, \"aim\": \"notch\" } }",
            // an unknown key
            "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"count\": 12, \"tempo\": 3 } }",
            // set_props with no prop, and with a grid of 5
            "{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"count\": 3 } }",
            "{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"test:heddle_prop/spike\" }, \"grid\": 5 } }",
            // set_props with neither an input nor a count
            "{ \"id\": \"spikes\", \"type\": \"stint:set_props\", \"settings\": { \"prop\": { \"model\": \"test:heddle_prop/spike\" } } }",
            // a drive naming no step
            "{ \"id\": \"drive\", \"type\": \"stint:drive\", \"settings\": { } }",
        };
        for (final String step : refused) {
            final List<String> log = new ArrayList<>();
            assertTrue(load(seq(step), log).sequence(S).isEmpty(), "refused: " + step);
            assertTrue(!log.isEmpty(), step);
        }
    }

    @Test
    void aSetPropsStepIsNeverOptional() {
        final List<String> log = new ArrayList<>();
        final String beat = "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"count\": 6 } }";
        assertTrue(load(seq(SPIKES.replace("\"type\": \"stint:set_props\"", "\"type\": \"stint:set_props\", \"optional\": true"), beat), log).sequence(S).isEmpty());
        assertTrue(log.get(0).contains("never optional"), log.toString());
        // control: required, it loads
        log.clear();
        assertTrue(load(seq(SPIKES, beat), log).sequence(S).isPresent(), log.toString());
    }

    @Test
    void aBeatIsNeverOptional() {
        final List<String> log = new ArrayList<>();
        final String beat = "{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"count\": 6 } }";
        final String optionalBeat = "{ \"id\": \"early\", \"type\": \"stint:beat\", \"optional\": true, \"settings\": { \"count\": 2 } }";
        assertTrue(load(seq(optionalBeat, beat), log).sequence(S).isEmpty());
        assertTrue(log.get(0).contains("stint:beat step is required"), log.toString());
        // control: two required beats one after the other load (only one is open at a time)
        log.clear();
        assertTrue(load(seq(optionalBeat.replace(", \"optional\": true", ""), beat), log).sequence(S).isPresent(), log.toString());
    }

    @Test
    void alongAndPropsNameAnEarlierSetPropsStep() {
        final List<String> log = new ArrayList<>();
        // a beat along a step that is not set_props, and a drive before its spikes
        assertTrue(load(seq("{ \"id\": \"strike\", \"type\": \"stint:beat\", \"settings\": { \"along\": \"mark\" } }"), log).sequence(S).isEmpty(), log.toString());
        assertTrue(log.get(0).contains("not a stint:set_props step"), log.toString());
        log.clear();
        assertTrue(load(seq("{ \"id\": \"drive\", \"type\": \"stint:drive\", \"settings\": { \"props\": \"spikes\" } }", SPIKES), log).sequence(S).isEmpty());
        // control: in order, it loads
        log.clear();
        assertTrue(load(seq(SPIKES, "{ \"id\": \"drive\", \"type\": \"stint:drive\", \"settings\": { \"props\": \"spikes\" } }"), log).sequence(S).isPresent(), log.toString());
    }

    private static PropLine spike(final int i) {
        return PropLine.of("p" + i, new PropModel.Model(ResourceLocation.parse("mypack:heddle_prop/spike")),
                new Anchor.Face(new BlockPos(30_000_000 - i, -64, -30_000_000), Direction.NORTH, 0.25F, 0.75F),
                PropPose.DEFAULT.withScale(0.5F).withOffset(new net.minecraft.world.phys.Vec3(0, 0.3, 0)), "rising")
                .changeTo("set", PropPose.DEFAULT.withScale(0.5F), Long.MAX_VALUE / 2, 6, dev.acemagex.heddle.api.Ease.OUT_CUBIC);
    }

    private static Rec rec() {
        return new Rec(new dev.acemagex.heddle.api.Target(TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), Level.OVERWORLD,
                new TargetId.AtBlock(BlockPos.ZERO)), List.of(BlockPos.ZERO)), T, 1);
    }

    @Test
    void propsRoundTripInTheRecordWithTheirStep() {
        final Rec r = rec();
        r.sequence = S;
        PropStore.set(r, "spikes", spike(0), NbtOps.INSTANCE);
        PropStore.set(r, "spikes", spike(1), NbtOps.INSTANCE);
        PropStore.set(r, "spikes", spike(0).changeTo("driven", PropPose.DEFAULT, 10, 8, dev.acemagex.heddle.api.Ease.IN_CUBIC), NbtOps.INSTANCE);
        assertEquals(2, r.props.size(), "the same key replaces");
        final Rec back = Rec.load(r.save(NbtOps.INSTANCE), NbtOps.INSTANCE);
        final List<StintProp> all = PropStore.all(back, NbtOps.INSTANCE);
        assertEquals(2, all.size());
        assertEquals("spikes", all.get(0).step());
        assertEquals("driven", all.get(0).line().state());
        assertEquals(spike(1), all.get(1).line());
        assertTrue(PropStore.change(back, "spikes", "p1", l -> l.changeTo("split", l.pose(), 20, 0, dev.acemagex.heddle.api.Ease.LINEAR), NbtOps.INSTANCE));
        assertEquals("split", PropStore.of(back, "spikes", NbtOps.INSTANCE).get(1).state());
        // a line that no longer reads is kept and skipped
        back.props.add(new CompoundTag());
        assertEquals(2, PropStore.all(back, NbtOps.INSTANCE).size());
        assertEquals(3, Rec.load(back.save(NbtOps.INSTANCE), NbtOps.INSTANCE).props.size(), "kept");
    }

    @Test
    void aRecordWithNoPropsSavesAsZeroPointOneDid() {
        final CompoundTag t = rec().save(NbtOps.INSTANCE);
        assertTrue(!t.contains("props") && !t.contains("props_format"));
    }

    @Test
    void propsAreBoundedPerStepAndKey() {
        final Rec r = rec();
        for (int i = 0; i < PropStore.MAX_PER_STEP; i++) PropStore.set(r, "a", spike(i), NbtOps.INSTANCE);
        try {
            PropStore.set(r, "a", spike(99), NbtOps.INSTANCE);
            throw new AssertionError("a 17th prop on one step");
        } catch (final IllegalArgumentException expected) {
            // refused
        }
        final PropLine longKey = PropLine.of("k".repeat(PropStore.MAX_KEY + 1), spike(0).model(), spike(0).at(), PropPose.DEFAULT, "");
        try {
            PropStore.set(r, "b", longKey, NbtOps.INSTANCE);
            throw new AssertionError("a key past " + PropStore.MAX_KEY);
        } catch (final IllegalArgumentException expected) {
            // refused
        }
    }

    @Test
    void aPropTakenBackFreesItsKeyAndAnEntityBackedPropIsRefused() {
        assertEquals("p0", SetProps.freeKey(List.of()));
        assertEquals("p0", SetProps.freeKey(List.of(spike(1), spike(2))), "p0 taken back: its key is free again");
        assertEquals("p3", SetProps.freeKey(List.of(spike(0), spike(1), spike(2))));
        final Rec r = rec();
        final PropLine backed = spike(0).withEntity(new dev.acemagex.heddle.api.PropBacking(ResourceLocation.parse("minecraft:armor_stand"), java.util.UUID.randomUUID()));
        try {
            PropStore.set(r, "a", backed, NbtOps.INSTANCE);
            throw new AssertionError("an entity-backed prop was stored");
        } catch (final IllegalArgumentException expected) {
            assertTrue(r.props.isEmpty());
        }
        // control: the same line without the entity is stored
        PropStore.set(r, "a", spike(0), NbtOps.INSTANCE);
        assertEquals(1, r.props.size());
    }

    /** set_props' shown data at 8 props, as Engine.shown builds it (the type's keys, then Stint's). */
    /** set_props' shown data at 8 props; with accuracy (0.3.0), also 8 ideal places, 8 accuracies and the score, as SetProps.shown writes them. */
    static CompoundTag setPropsShownForTest(final boolean accuracy) {
        final CompoundTag t = setPropsShown();
        if (!accuracy) return t;
        final net.minecraft.nbt.ListTag ideals = new net.minecraft.nbt.ListTag();
        final net.minecraft.nbt.ListTag acc = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < SetProps.MAX_COUNT; i++) {
            ideals.add(Anchor.CODEC.encodeStart(NbtOps.INSTANCE, new Anchor.Face(new BlockPos(30_000_000 - i, 319, -30_000_000), Direction.WEST, 0.123F, 0.987F)).getOrThrow());
            acc.add(net.minecraft.nbt.DoubleTag.valueOf(0.123456789));
        }
        t.put("ideals", ideals);
        t.put("accuracy", acc);
        t.putDouble("score", 0.5);
        t.putBoolean("take_back", false);
        t.putBoolean("lenient", true);
        return t;
    }

    private static CompoundTag setPropsShown() {
        final Rec r = rec();
        for (int i = 0; i < SetProps.MAX_COUNT; i++) PropStore.set(r, "spikes", spike(i), NbtOps.INSTANCE);
        final CompoundTag t = new CompoundTag();
        t.putInt("count", 8);
        t.putInt("set", 8);
        t.putInt("grid", 4);
        t.putDouble("min_spacing", 8);
        t.putDouble("max_gap", 32);
        t.put("prop", PropModel.CODEC.encodeStart(NbtOps.INSTANCE, spike(0).model()).getOrThrow());
        t.put("pose", PropPose.CODEC.encodeStart(NbtOps.INSTANCE, PropPose.DEFAULT.withScale(0.5F)).getOrThrow());
        final ListTag props = PropStore.shown(r, "spikes", NbtOps.INSTANCE).orElseThrow();
        t.put(StintProp.SHOWN_KEY, props);
        return t;
    }

    /** A beat's shown data at its bounds: 63 notches over a web of 192 points, every beat resolved. */
    private static CompoundTag beatShown() {
        final List<Anchor.Face> pts = new ArrayList<>();
        for (int i = 0; i < Web.MAX_POINTS; i++) pts.add(new Anchor.Face(new BlockPos(30_000_000 - i, 319, -30_000_000), Direction.UP, 0.123F, 0.987F));
        final List<Float> notches = new ArrayList<>();
        for (int i = 0; i < Web.MAX_NOTCHES; i++) notches.add(i * 1.5F);
        final CompoundTag t = new CompoundTag();
        t.putInt("period", 100);
        t.putDouble("window", 49.9);
        t.putString("crack", BeatStep.DEFAULT_CRACK.toString());
        new Web(pts, notches).write(t);
        t.putInt("n", Web.MAX_NOTCHES);
        t.putString("aim", "notch");
        t.putByteArray("hits", new byte[BeatStep.MAX_BEATS]);
        return t;
    }

    static int nbt(final CompoundTag t) throws java.io.IOException {
        final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        net.minecraft.nbt.NbtIo.write(t, new java.io.DataOutputStream(out));
        return out.size();
    }

    @Test
    void eachStepsShownDataFitsItsFourKibibytes() throws java.io.IOException {
        final int props = nbt(setPropsShown());
        final int beat = nbt(beatShown());
        assertTrue(props <= Summary.MAX_SHOWN, "set_props at 8 props: " + props);
        assertTrue(beat <= Summary.MAX_SHOWN, "the beat at its bounds: " + beat);
        // control: the props of two such steps together would not fit one step's shown data
        final CompoundTag two = setPropsShown();
        final ListTag doubled = two.getList(StintProp.SHOWN_KEY, 10).copy();
        doubled.addAll(two.getList(StintProp.SHOWN_KEY, 10).copy());
        two.put(StintProp.SHOWN_KEY, doubled);
        assertTrue(nbt(two) > props, "the measure counts the props");
    }

    @Test
    void theTierTwoSummaryAtItsBoundsDropsNothing() {
        final TargetIdentity id = TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), ResourceKey.create(Registries.DIMENSION,
                ResourceLocation.parse("minecraft:overworld")), new TargetId.AtBlock(new BlockPos(30_000_000, -64, -30_000_000)));
        final List<Summary.StepLine> steps = List.of(
                new Summary.StepLine("mark", ResourceLocation.parse("stint:mark"), StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.empty()),
                new Summary.StepLine("spikes", SetProps.ID, StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.of(setPropsShown())),
                new Summary.StepLine("strike", BeatStep.ID, StepState.PASSED, OptionalDouble.of(1), OptionalLong.empty(), Optional.of(beatShown())),
                new Summary.StepLine("drive", Drive.ID, StepState.PENDING, OptionalDouble.empty(), OptionalLong.empty(), Optional.empty()));
        final List<Long> members = new ArrayList<>();
        for (int i = 0; i < Summary.MAX_MEMBERS; i++) members.add(Long.MAX_VALUE - i);
        final List<Summary.PreviewLine> preview = List.of(new Summary.PreviewLine("stint.number.richness", 100));
        final CompoundTag params = new CompoundTag();
        params.putString("step", "spikes");
        final Summary s = new Summary(id, ResourceLocation.parse("faetouched:vein/deepslate_tin"), Optional.of(ResourceLocation.parse("faetouched:vein/tier2")), false,
                steps, Map.of("richness", 100.0), preview, members, Optional.of(new Summary.Playing(Drive.CHOREOGRAPHY, Long.MAX_VALUE, 20, params)));
        final List<String> dropped = new ArrayList<>();
        final Summary fit = s.fit(dropped::add);
        assertEquals(List.of(), dropped, "nothing dropped at " + s.bytes() + " bytes");
        assertTrue(fit.bytes() <= Summary.MAX_BYTES);
    }
}
