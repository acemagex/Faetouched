package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.net.Summary;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * Stint 0.13.0 (B-223; docs/api-sketch-0.13.md, section 1): "the affected area should spread out from where you click in
 * chunks, with a small particle effect and tink sound on each chunk as it propogates".
 */
class SpreadTest {

    private static final Spread.Pace PACE = new Spread.Pace(0.125, 2, Optional.empty(), 2);
    private static final long START = 1_000;

    /** A click on a line and what it cut. */
    private record Click(Tracing.Layout layout, BitSet cut, Spread spread) { }

    private static Click click(final Tracing.Layout l, final BitSet before, final Vec3 place, final int number, final long at) {
        final BitSet cut = (BitSet) before.clone();
        final Vec3 on = Chiselling.cut(l, cut, place, 1, 0.25);
        final BitSet fresh = (BitSet) cut.clone();
        fresh.andNot(before);
        return new Click(l, cut, Spread.of(number, at, on, fresh));
    }

    private static Tracing.Layout layout(final List<List<Vec3>> paths) {
        return Tracing.layout(paths, Chiselling.spacing(1));
    }

    private static Tracing.Layout straight(final double length) {
        return layout(List.of(List.of(Vec3.ZERO, new Vec3(length, 0, 0))));
    }

    private static BitSet dark(final Click c, final long ticks) {
        return Spread.dark(c.layout, c.cut, List.of(c.spread), PACE, START + ticks);
    }

    /** The farthest dark place from the click. */
    private static double reach(final Click c, final BitSet dark) {
        final Vec3[] m = Tracing.middles(c.layout);
        return dark.stream().mapToDouble(i -> m[i].distanceTo(c.spread.at())).max().orElse(0);
    }

    @Test
    void aClickGoesDarkOutwardFourChunksInEightTicks() {
        final Click c = click(straight(4), new BitSet(), new Vec3(2, 0, 0), 1, START);
        assertEquals(c.cut, c.spread.stations());
        assertEquals(3, c.spread.last(c.layout, PACE));
        assertEquals(START + 8, c.spread.end(c.layout, PACE));
        BitSet before = new BitSet();
        for (int k = 0; k < 4; k++) {
            final BitSet now = dark(c, 2 * k);
            assertEquals(now, dark(c, 2 * k + 1), "two ticks a chunk");
            final BitSet more = (BitSet) now.clone();
            more.andNot(before);
            assertEquals(4, more.cardinality(), "an eighth of a block each way: chunk " + k);
            before.andNot(now);
            assertTrue(before.isEmpty(), "nothing goes pale again");
            assertTrue(reach(c, now) <= 0.125 * (k + 1) + 1e-6, "not past its chunk: " + reach(c, now));
            // one stretch round the click
            assertEquals(now.cardinality(), now.length() - now.nextSetBit(0));
            assertEquals(2, c.spread.places(c.layout, PACE, k).size() + (k == 0 ? 1 : 0), "chips on both sides, the first chunk one stretch");
            before = now;
        }
        assertEquals(c.cut, dark(c, 6), "the whole cut");
        assertTrue(c.spread.places(c.layout, PACE, 4).isEmpty());
        // clicked on a station's middle, the cut ends on a chunk's border: its last stations are no chunk of their own
        final Click even = click(straight(4), new BitSet(), new Vec3(2.03125, 0, 0), 1, START);
        assertEquals(17, even.cut.cardinality());
        assertEquals(3, even.spread.last(even.layout, PACE));
    }

    @Test
    void nothingGoesPaleWhenAClientsClockIsSetBack() {
        final Click c = click(straight(4), new BitSet(), new Vec3(2, 0, 0), 1, START);
        assertEquals(dark(c, 4), Spread.dark(c.layout, c.cut, List.of(c.spread), PACE, START + 3, s -> 2));
        assertEquals(dark(c, 6), Spread.dark(c.layout, c.cut, List.of(c.spread), PACE, START + 6, s -> 2));
    }

    @Test
    void theFirstChunkIsDarkWhateverTheClocksSay() {
        final Click c = click(straight(4), new BitSet(), new Vec3(2, 0, 0), 1, START);
        assertEquals(dark(c, 0), dark(c, -7), "a client whose clock is behind");
        assertEquals(4, dark(c, -7).cardinality());
        assertEquals(c.cut, dark(c, 1_000_000));
        // one who comes midway is there: the chunk it has come to, not the first
        assertEquals(2, c.spread.reached(PACE, START + 5));
        assertEquals(1, c.spread.heardBefore(PACE, START + 5), "so the two before are not heard late");
        assertEquals(-1, c.spread.heardBefore(PACE, START + 2), "a clock a little ahead misses nothing");
        assertEquals(-1, c.spread.heardBefore(PACE, START - 7));
    }

    @Test
    void aSpreadTheServerIsDoneWithRunsToItsEndHere() {
        final Click a = click(straight(4), new BitSet(), new Vec3(1, 0, 0), 1, START);
        final Click b = click(a.layout, a.cut, new Vec3(3, 0, 0), 2, START + 7);
        assertEquals(List.of(a.spread, b.spread), Spread.going(List.of(a.spread), List.of(b.spread), a.layout, PACE, START + 7));
        assertEquals(List.of(b.spread), Spread.going(List.of(a.spread), List.of(b.spread), a.layout, PACE, START + 8));
        assertEquals(List.of(a.spread), Spread.going(List.of(a.spread), List.of(), a.layout, PACE, START + 7), "its step passed");
        assertEquals(List.of(a.spread), Spread.going(List.of(a.spread), List.of(a.spread), a.layout, PACE, START + 1), "once");
    }

    @Test
    void whatWasCutBeforeStaysDarkAndTwoSpreadsRunSideBySide() {
        final Tracing.Layout l = straight(4);
        final Click a = click(l, new BitSet(), new Vec3(1, 0, 0), 1, START);
        final Click b = click(l, a.cut, new Vec3(1.6, 0, 0), 2, START + 3);
        assertFalse(a.spread.stations().intersects(b.spread.stations()), "each station is one click's");
        final BitSet now = Spread.dark(l, b.cut, List.of(a.spread, b.spread), PACE, START + 4);
        final BitSet want = dark(a, 4);
        final BitSet second = Spread.dark(l, b.spread.stations(), List.of(b.spread), PACE, START + 4);
        assertFalse(second.isEmpty());
        assertTrue(second.cardinality() < b.spread.stations().cardinality());
        want.or(second);
        assertEquals(want, now);
        // the first dropped as over: all of it dark
        final BitSet later = Spread.dark(l, b.cut, List.of(b.spread), PACE, START + 4);
        final BitSet all = (BitSet) a.cut.clone();
        all.or(second);
        assertEquals(all, later);
    }

    @Test
    void aSecondLegJoinsAsTheSpreadReachesItAndASliverComesLast() {
        // a leg 0.3 beside the first, and the first's end a sliver past the reach
        final Tracing.Layout l = layout(List.of(List.of(Vec3.ZERO, new Vec3(2.6, 0, 0)), List.of(new Vec3(0, 0.3, 0), new Vec3(2.6, 0.3, 0))));
        final Click c = click(l, new BitSet(), new Vec3(1.95, 0, 0), 1, START);
        final int second = l.first()[1];
        assertTrue(c.cut.nextSetBit(second) >= 0, "the click cuts both");
        assertTrue(dark(c, 2).nextSetBit(second) < 0, "0.3 away: not in the first two chunks");
        assertTrue(dark(c, 4).nextSetBit(second) >= 0, "but in the third");
        assertTrue(c.cut.get(l.count()[0] - 1), "the sliver is cut with the click");
        assertFalse(dark(c, 6).get(l.count()[0] - 1));
        assertEquals(c.cut, dark(c, c.spread.end(l, PACE) - START - 1), "and dark before the end");
        assertTrue(c.spread.end(l, PACE) - START <= PACE.longest(1));
    }

    @Test
    void twoLegsOnOneLineChipOnce() {
        final Tracing.Layout l = layout(List.of(List.of(Vec3.ZERO, new Vec3(3, 0, 0)), List.of(new Vec3(3, 0, 0), Vec3.ZERO)));
        final Click c = click(l, new BitSet(), new Vec3(1.5, 0, 0), 1, START);
        assertEquals(1, c.spread.places(l, PACE, 0).size());
        assertEquals(2, c.spread.places(l, PACE, 2).size());
        // a line whose length is off the stations' grid: the two legs' stations lie out of step
        for (final double length : new double[] {3.03125, 3.0625, 2.97, 3.1}) {
            final Tracing.Layout off = layout(List.of(List.of(Vec3.ZERO, new Vec3(length, 0, 0)), List.of(new Vec3(length, 0, 0), Vec3.ZERO)));
            final Click o = click(off, new BitSet(), new Vec3(1.5, 0, 0), 1, START);
            for (int k = 1; k <= o.spread.last(off, PACE); k++) assertTrue(o.spread.places(off, PACE, k).size() <= 2, length + " long, chunk " + k + ": " + o.spread.places(off, PACE, k).size());
        }
        // a longer reach lays its stations farther apart
        final Tracing.Layout far = Tracing.layout(List.of(List.of(Vec3.ZERO, new Vec3(9, 0, 0)), List.of(new Vec3(9, 0, 0), Vec3.ZERO)), Chiselling.spacing(4));
        final BitSet cut = new BitSet();
        final Vec3 on = Chiselling.cut(far, cut, new Vec3(4.5, 0, 0), 4, 0.25);
        final Spread wide = Spread.of(1, START, on, cut);
        final Spread.Pace half = new Spread.Pace(0.5, 2, Optional.empty(), 2);
        assertEquals(1, wide.places(far, half, 0).size());
        assertEquals(2, wide.places(far, half, 2).size());
        for (final int i : c.spread.places(l, PACE, 2)) assertEquals(0.3125, Spread.middle(l, i).distanceTo(c.spread.at()), 0.07);
    }

    @Test
    void chipsComeOffTheFaceTheLineLiesOn() {
        // over a block's edge: up a face of x, then along the top, the corner given twice
        final List<Vec3> path = List.of(new Vec3(0, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 1, 0), new Vec3(1, 1, 0));
        final Tracing.Layout l = layout(List.of(path));
        final List<byte[]> faces = List.of(new byte[] {4, 4, 1, 1});
        assertEquals(4, Spread.face(l, faces, 0));
        assertEquals(4, Spread.face(l, faces, 15));
        assertEquals(1, Spread.face(l, faces, 16));
        assertEquals(1, Spread.face(l, faces, 31));
    }

    @Test
    void theSoundFadesOutwardAndIsTheSameForEverybody() {
        final Spread s = new Spread(3, START, Vec3.ZERO, List.of());
        for (int k = 0; k < 12; k++) {
            assertTrue(Spread.volume(k + 1) <= Spread.volume(k) && Spread.volume(k) >= 0.5F);
            assertTrue(s.pitch(k) >= 1.3F && s.pitch(k) <= 1.61F);
            assertTrue(s.pitch(k) != s.pitch(k + 1));
        }
        assertTrue(Spread.volume(3) < Spread.volume(0));
    }

    // ---- the settings, the state, what is shown --------------------------------------------------------------------------

    private static final String PATH = "\"path\": { \"type\": \"stint:points\", \"paths\": [ [[0, 1, 0], [1, 1, 0]] ] }";

    private static DataResult<ChiselStep.Settings> read(final String more) {
        return new ChiselStep(id -> Optional.of(PointsSource.INSTANCE)).settings(new StepSettings(TestEnv.json("{ " + PATH + more + " }"), TestEnv.RULES, ResourceLocation.parse("mypack:seq"), "chisel"));
    }

    @Test
    void theSpreadAndTheGrainAreRead() {
        assertEquals(Optional.empty(), read("").getOrThrow().spread(), "a file without it plays as before");
        assertEquals(0, read("").getOrThrow().look().grain());
        assertEquals(new Spread.Pace(0.125, 2, Optional.empty(), 0), read(", \"spread\": {}").getOrThrow().spread().orElseThrow());
        assertEquals(new Spread.Pace(0.25, 3, Optional.of(ResourceLocation.parse("minecraft:block.lantern.hit")), 4),
                read(", \"spread\": { \"chunk\": 0.25, \"ticks\": 3, \"sound\": \"minecraft:block.lantern.hit\", \"particles\": 4 }").getOrThrow().spread().orElseThrow());
        assertEquals(0.3F, read(", \"look\": { \"cut_grain\": 0.3 }").getOrThrow().look().grain());
        for (final String bad : List.of("\"spread\": 1", "\"spread\": { \"chunk\": 0.01 }", "\"spread\": { \"ticks\": 0 }", "\"spread\": { \"ticks\": 1.5 }", "\"spread\": { \"particles\": 9 }",
                "\"spread\": { \"pace\": 1 }", "\"look\": { \"cut_grain\": 1.5 }", "\"look\": { \"cut_grain\": -0.1 }",
                // half of 8 and a sliver in chunks of a 32nd: some 20 seconds
                "\"reach\": 8, \"spread\": { \"chunk\": 0.03125, \"ticks\": 2 }")) {
            assertTrue(read(", " + bad).error().isPresent(), bad);
        }
    }

    private static ChiselStep.State state(final Click c, final List<Spread> spreads) {
        final List<Double> points = new ArrayList<>();
        final List<Integer> counts = new ArrayList<>();
        final List<Byte> faces = new ArrayList<>();
        for (final List<Vec3> p : c.layout.paths()) {
            counts.add(p.size());
            for (final Vec3 v : p) {
                points.addAll(List.of(v.x, v.y, v.z));
                faces.add((byte) 1);
            }
        }
        return new ChiselStep.State(points, counts, faces, c.layout.spacing(), c.cut.toLongArray(), spreads.size(), spreads);
    }

    @Test
    void theStepWaitsForTheLastSpreadAndAStateWithoutOneReads() {
        final Click c = click(straight(1), new BitSet(), new Vec3(0.5, 0, 0), 1, START);
        final ChiselStep.State s = state(c, List.of(c.spread));
        assertEquals(1, s.share(), 1e-12, "it counts at the click");
        assertEquals(8, ChiselStep.left(s, Optional.of(PACE), START));
        assertEquals(1, ChiselStep.left(s, Optional.of(PACE), START + 7));
        assertEquals(0, ChiselStep.left(s, Optional.of(PACE), START + 8));
        assertEquals(0, ChiselStep.left(s, Optional.empty(), START), "the data no longer spreads");
        final CompoundTag t = (CompoundTag) ChiselStep.State.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow();
        final ChiselStep.State back = ChiselStep.State.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow();
        assertEquals(s.spreads(), back.spreads());
        t.remove("spreads");
        assertEquals(List.of(), ChiselStep.State.CODEC.parse(NbtOps.INSTANCE, t).getOrThrow().spreads(), "0.12's");
    }

    private static int bytes(final CompoundTag t) throws Exception {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.write(t, new DataOutputStream(out));
        return out.size();
    }

    @Test
    void spreadsAreShownWhileThereIsRoomTheLatestFirst() throws Exception {
        final Click c = click(straight(4), new BitSet(), new Vec3(2, 0, 0), 1, START);
        final List<Spread> eight = new ArrayList<>();
        for (int i = 1; i <= 8; i++) eight.add(new Spread(i, START + i, c.spread.at(), c.spread.runs()));
        final CompoundTag t = new CompoundTag();
        ChiselStep.showSpreads(t, eight, Optional.of(PACE));
        assertEquals(eight, t.getList("spreads", Tag.TAG_COMPOUND).stream().map(x -> Spread.read((CompoundTag) x)).toList());
        assertEquals(PACE, Spread.pace(t.getCompound("pace")));
        assertTrue(bytes(t) < 1200, bytes(t) + " bytes for eight");
        // beside a line that nearly fills a step's share: the latest few, and never past the limit
        final CompoundTag full = new CompoundTag();
        full.put("cut", new LongArrayTag(new long[430]));
        ChiselStep.showSpreads(full, eight, Optional.of(PACE));
        final List<Integer> kept = full.getList("spreads", Tag.TAG_COMPOUND).stream().map(x -> Spread.read((CompoundTag) x).number()).toList();
        assertTrue(!kept.isEmpty() && kept.size() < 8, "kept " + kept);
        assertEquals(8, kept.get(kept.size() - 1));
        assertTrue(bytes(full) <= Summary.MAX_SHOWN - 256, bytes(full) + " bytes");
        final CompoundTag none = new CompoundTag();
        none.put("cut", new LongArrayTag(new long[480]));
        ChiselStep.showSpreads(none, eight, Optional.of(PACE));
        assertEquals(java.util.Set.of("cut"), none.getAllKeys());
    }

    @Test
    void theCutIsUnevenInTheGrooveAlone() {
        final Click c = click(straight(4), new BitSet(), new Vec3(2, 0, 0), 1, START);
        final WebDrawing.Pieces p = WebDrawing.pieces(List.of(new double[] {0, 4}), c.layout, c.cut, 0, 0x66000000, -1);
        assertTrue(p.grooveMarks(0.3F).stream().allMatch(m -> m.grain() == 0.3F && m.blend() == dev.acemagex.heddle.api.Blend.DARKEN));
        assertTrue(p.lineMarks().stream().allMatch(m -> m.grain() == 0));
        // the light laid on is even, and what it has not reached is not
        final WebDrawing.Pieces lit = WebDrawing.lit(List.of(new double[] {0, 4}), c.layout, c.cut, 0, 0x66000000, -1, 0, 2, false, 0xFFFFE082);
        for (final var m : lit.grooveMarks(0.3F)) assertEquals(m.blend() == dev.acemagex.heddle.api.Blend.DARKEN ? 0.3F : 0, m.grain());
        assertTrue(lit.grooveMarks(0.3F).stream().anyMatch(m -> m.grain() > 0));
    }
}
