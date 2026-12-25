package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Stint 0.11.0 (B-206; docs/api-sketch-0.11.md, sections 1 and 2): a line cut by clicks, and a trace that keeps what is drawn. */
class ChiselTest {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final String PATH = "\"path\": { \"type\": \"stint:points\", \"paths\": [ [[0, 1, 0], [1, 1, 0]] ] }";

    private static Optional<TracePathSource> source(final ResourceLocation id) {
        return id.equals(PointsSource.ID) ? Optional.of(PointsSource.INSTANCE) : id.equals(WebSource.ID) ? Optional.of(WebSource.INSTANCE) : Optional.empty();
    }

    private static DataResult<ChiselStep.Settings> read(final String json) {
        return new ChiselStep(ChiselTest::source).settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "chisel"));
    }

    private static Tracing.Layout layout(final double reach, final Vec3... points) {
        return Tracing.layout(List.of(List.of(points)), Chiselling.spacing(reach));
    }

    private static double length(final Tracing.Layout l, final BitSet cut) {
        return cut.cardinality() * l.spacing();
    }

    // ---- the settings ----------------------------------------------------------------------------------------------

    @Test
    void aLineMovesWithItsPieceAndKeepsWhatWasDone() {
        final net.minecraft.core.Vec3i by = new net.minecraft.core.Vec3i(2, -1, 5);
        final ChiselStep.State c = new ChiselStep.State(List.of(0.5, 1.0, 2.0), List.of(1), List.of((byte) 3), 0.1, new long[] {5}, 2,
                List.of(new Spread(1, 7, new Vec3(0.5, 1, 2), List.of(1)))).moved(by);
        assertEquals(List.of(2.5, 0.0, 7.0), c.points());
        assertEquals(new Vec3(2.5, 0, 7), c.spreads().get(0).at());
        assertEquals(5, c.cut()[0]);
        final TraceStep.State t = new TraceStep.State(List.of(0.5, 1.0, 2.0), List.of(1), List.of((byte) 3), new long[] {9}, 4, 3, 1, 0, 0.2,
                List.of(0.0, 0.0, 0.0), 1, List.of(1.0, 1.0, 1.0), Optional.empty(), Optional.of(new dev.acemagex.stint.api.TraceSurface(new Vec3(0.5, 1, 2), net.minecraft.core.Direction.SOUTH, 1, 1))).moved(by);
        assertEquals(new Vec3(2.5, 0, 7), t.surface().orElseThrow().centre());
        assertEquals(List.of(2.5, 0.0, 7.0), t.points());
        assertEquals(List.of(2.0, -1.0, 5.0), t.lastAt());
        assertEquals(List.of(3.0, 0.0, 6.0), t.countedAt());
        assertEquals(3, t.on());
        assertEquals(List.of(), TraceStep.State.NONE.moved(by).lastAt());
    }

    @Test
    void theChiselReadsItsSettings() {
        final ChiselStep.Settings d = read("{ " + PATH + " }").getOrThrow();
        assertEquals(1, d.reach(), 1e-12);
        assertEquals(0.25, d.tolerance(), 1e-12);
        assertEquals(1, d.complete(), 1e-12);
        assertEquals(Optional.empty(), d.mines());
        assertEquals(ChiselStep.Look.DEFAULT, d.look());
        final ChiselStep.Settings s = read("{ \"path\": { \"type\": \"stint:web\", \"along\": \"spikes\" }, \"reach\": 1.5, \"tolerance\": 0.3, \"complete\": 0.9,"
                + " \"sound\": \"minecraft:block.stone.hit\", \"effect\": \"mypack:chip\","
                + " \"look\": { \"guide_colour\": 4294967295, \"cut_colour\": 4278190080, \"width\": 0.1 } }").getOrThrow();
        assertEquals("spikes", ((WebSource.Settings) s.sourceSettings()).along());
        assertEquals(1.5, s.reach(), 1e-12);
        assertEquals(Optional.of(ResourceLocation.parse("minecraft:block.stone.hit")), s.sound());
        assertEquals(new ChiselStep.Look(-1, 0xFF000000, 0.1F, 0), s.look());
        for (final String bad : List.of("{ }", "{ \"path\": { \"type\": \"mypack:none\" } }", "{ " + PATH + ", \"reach\": 0.05 }", "{ " + PATH + ", \"reach\": 9 }",
                "{ " + PATH + ", \"tolerance\": 0 }", "{ " + PATH + ", \"complete\": 1.1 }", "{ " + PATH + ", \"tool\": \"minecraft:iron_ore\" }",
                "{ " + PATH + ", \"look\": { \"stroke_colour\": 1 } }", "{ " + PATH + ", \"legs\": \"kept\" }")) {
            assertTrue(read(bad).error().isPresent(), bad);
        }
    }

    @Test
    void aTraceNoLongerAsksForWholeLegs() {
        final TraceStep t = new TraceStep(ChiselTest::source);
        final DataResult<TraceStep.Settings> r = t.settings(new StepSettings(TestEnv.json("{ " + PATH + ", \"legs\": \"whole\" }"), TestEnv.RULES, S, "trace"));
        assertTrue(r.error().orElseThrow().message().contains("legs"), "refused by name");
    }

    // ---- one click -------------------------------------------------------------------------------------------------

    @Test
    void aClickCutsItsReachRoundIt() {
        final Tracing.Layout l = layout(1, new Vec3(0, 0, 0), new Vec3(4, 0, 0));
        final BitSet cut = new BitSet();
        final Vec3 at = Chiselling.cut(l, cut, new Vec3(2, 0, 0.2), 1, 0.25);
        assertEquals(new Vec3(2, 0, 0), at, "the line's point, not the click's");
        assertEquals(1, length(l, cut), l.spacing() + 1e-9);
        assertTrue(cut.get(l.station(0, 1.6)) && cut.get(l.station(0, 2.4)), "both ways");
        assertFalse(cut.get(l.station(0, 1.4)) || cut.get(l.station(0, 2.6)), "and no farther");
        // the same place again: nothing, and off the line: nothing
        final BitSet before = (BitSet) cut.clone();
        assertNull(Chiselling.cut(l, cut, new Vec3(2, 0, 0), 1, 0.25));
        assertNull(Chiselling.cut(l, cut, new Vec3(3.5, 0, 0.3), 1, 0.25), "past the tolerance");
        assertEquals(before, cut);
        // a longer reach cuts more
        final Tracing.Layout wide = layout(2, new Vec3(0, 0, 0), new Vec3(4, 0, 0));
        final BitSet more = new BitSet();
        Chiselling.cut(wide, more, new Vec3(2, 0, 0), 2, 0.25);
        assertEquals(2, length(wide, more), wide.spacing() + 1e-9);
    }

    @Test
    void aClickOnPaleLineAlwaysCutsHoweverFarApartTheStationsLie() {
        // a state laid for a reach of 8, then a reload that asks for 0.25
        final Tracing.Layout l = layout(8, new Vec3(0, 0, 0), new Vec3(6, 0, 0));
        final BitSet cut = new BitSet();
        for (int i = 0; i < l.total(); i++) {
            assertNotNull(Chiselling.cut(l, cut, new Vec3(i * l.spacing() + 0.01, 0, 0), 0.25, 0.25), "station " + i);
        }
        assertEquals(l.total(), cut.cardinality());
        // two legs on one line, out of step with each other: the second's pale stations answer too
        final Tracing.Layout two = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(6.3, 0, 0)), List.of(new Vec3(6.3, 0, 0), new Vec3(0, 0, 0))), Chiselling.spacing(8));
        final BitSet both = new BitSet();
        both.set(0, two.count()[0]);
        for (double x = 0.05; x < 6.3; x += 0.1) {
            if (both.get(two.station(1, 6.3 - x))) continue;
            assertNotNull(Chiselling.cut(two, both, new Vec3(x, 0, 0), 0.1, 0.25), "the second leg at " + x);
        }
        assertEquals(two.total(), both.cardinality());
    }

    @Test
    void aWebLaidForALongReachIsStillCutWholeByShortClicks() {
        // a web's leg often goes out and back over its own line: each click on pale line must cut, at every pass
        final Random random = new Random(206);
        for (int n = 0; n < 60; n++) {
            final List<BlockPos> v = grown(20 + random.nextInt(29), random);
            final List<Anchor.Face> props = Ideals.sphere(v, Shell.of(v).faces(), 3, 3);
            final List<List<Vec3>> paths = new ArrayList<>();
            for (final List<TracePoint> p : WebSource.paths(Web.wrapped(Shell.of(v), v, props, 9, 32).orElseThrow())) paths.add(p.stream().map(TracePoint::at).toList());
            final Tracing.Layout l = Tracing.layout(paths, Chiselling.spacing(8));
            final BitSet cut = new BitSet();
            for (int at = cut.nextClearBit(0); at < l.total(); at = cut.nextClearBit(at)) {
                int p = 0;
                while (at >= l.first()[p] + l.count()[p]) p++;
                // a tenth into the station, not its middle: the middle lies within any reach of itself, whatever the rule
                final Vec3 click = Tracing.at(l, p, Math.min(l.lengths()[p], (at - l.first()[p] + 0.1) * l.spacing()));
                assertNotNull(Chiselling.cut(l, cut, click, 0.1, 0.25), "vein " + n + ", station " + at);
                assertTrue(cut.get(at), "vein " + n + ": the pale station clicked is the one cut, " + at);
            }
        }
    }

    @Test
    void aCornerOnTheBorderOfTwoStationsAnswersForBoth() {
        final Tracing.Layout l = layout(8, new Vec3(0, 0, 0), new Vec3(1, 0, 0), new Vec3(1, 1, 0));
        final int after = l.station(0, 1.1);
        final BitSet cut = new BitSet();
        cut.set(after, l.total());
        // past the bend the nearest of the line is the corner itself; the station before it is still pale
        assertNotNull(Chiselling.cut(l, cut, new Vec3(1.1, -0.1, 0), 0.1, 0.25));
        assertTrue(cut.get(after - 1));
    }

    // ---- which line a client draws ---------------------------------------------------------------------------------

    private static dev.acemagex.stint.api.client.ClientStep step(final String id, final dev.acemagex.stint.api.StepState state, final boolean line) {
        final CompoundTag t = new CompoundTag();
        if (line) t.put("paths", new net.minecraft.nbt.ListTag());
        return new dev.acemagex.stint.api.client.ClientStep(id, ChiselStep.ID, state, java.util.OptionalDouble.empty(), java.util.OptionalLong.empty(), line ? Optional.of(t) : Optional.empty());
    }

    private static String drawn(final dev.acemagex.stint.api.client.ClientStep... steps) {
        return dev.acemagex.stint.client.ChiselDrawn.of(List.of(steps)).map(dev.acemagex.stint.api.client.ClientStep::id).orElse("-");
    }

    @Test
    void whileALightRunsAlongAnyLineTheChiselDrawsNone() {
        final var passed = dev.acemagex.stint.api.StepState.PASSED;
        final var lit = step("a", passed, true);
        lit.shown().get().put(dev.acemagex.stint.run.Engine.FINISH, new CompoundTag());
        assertEquals("-", drawn(lit));
        assertEquals("-", drawn(lit, step("b", passed, true)));
        assertEquals("b", drawn(step("a", passed, true), step("b", passed, true)));
    }

    @Test
    void theOpenStepsLineIsDrawnOrElseTheLast() {
        final var open = dev.acemagex.stint.api.StepState.PENDING;
        final var passed = dev.acemagex.stint.api.StepState.PASSED;
        assertEquals("-", drawn(step("a", open, false)));
        assertEquals("a", drawn(step("a", open, true), step("b", open, false)), "the second has not begun");
        assertEquals("a", drawn(step("a", passed, true), step("b", open, false)));
        assertEquals("b", drawn(step("a", passed, true), step("b", open, true)));
        assertEquals("b", drawn(step("a", passed, true), step("b", passed, true)), "whoever looks, and whenever they came");
    }

    @Test
    void theLineIsLaidOnThePointsClientsSee() {
        final Vec3 o = new Vec3(-40, 70, 12);
        final List<List<TracePoint>> paths = List.of(List.of(new TracePoint(o.add(0.1003, 1, 0.3331), new Vec3(0, 1, 0)), new TracePoint(o.add(3.7777, 1, 0.3331), new Vec3(0, 1, 0))));
        final List<TracePoint> laid = Line.asShown(paths, o).get(0);
        final List<Vec3> seen = Tracing.unquantise(Tracing.quantise(laid.stream().map(TracePoint::at).toList(), o), o);
        assertEquals(laid.stream().map(TracePoint::at).toList(), seen, "sent and read back, the same to the last bit");
        assertEquals(0, laid.get(0).at().distanceTo(paths.get(0).get(0).at()), 0.002);
        assertEquals(new Vec3(0, 1, 0), laid.get(1).normal());
    }

    @Test
    void twoLegsOnOneLineAreCutTogetherAndTheFarSideOfABlockIsNot() {
        final List<Vec3> out = List.of(new Vec3(0, 1, 0.5), new Vec3(3, 1, 0.5));
        final List<Vec3> back = List.of(new Vec3(3, 1, 0.5), new Vec3(0, 1, 0.5));
        final List<Vec3> under = List.of(new Vec3(0, 0, 0.5), new Vec3(3, 0, 0.5));
        final Tracing.Layout l = Tracing.layout(List.of(out, back, under), Chiselling.spacing(1));
        final BitSet cut = new BitSet();
        assertNotNull(Chiselling.cut(l, cut, new Vec3(1.5, 1, 0.5), 1, 0.25));
        final int each = cut.get(0, l.first()[1]).cardinality();
        assertTrue(each >= 15);
        assertEquals(each, cut.get(l.first()[1], l.first()[2]).cardinality(), 1, "the other leg on the same line");
        assertEquals(0, cut.get(l.first()[2], l.total()).cardinality(), "the block's other face");
    }

    @Test
    void aSliverBesideACutGoesWithItAndALongerStretchStays() {
        final Tracing.Layout l = layout(1, new Vec3(0, 0, 0), new Vec3(6, 0, 0));
        final BitSet cut = new BitSet();
        Chiselling.cut(l, cut, new Vec3(1, 0, 0), 1, 0.25);      // 0.5 to 1.5
        Chiselling.cut(l, cut, new Vec3(2.2, 0, 0), 1, 0.25);    // 1.7 to 2.7: 0.2 between them
        assertTrue(cut.get(l.station(0, 0.6), l.station(0, 2.6)).cardinality() == l.station(0, 2.6) - l.station(0, 0.6), "the 0.2 between them went too");
        Chiselling.cut(l, cut, new Vec3(3.6, 0, 0), 1, 0.25);    // 3.1 to 4.1: 0.4 between them
        assertFalse(cut.get(l.station(0, 2.9)), "0.4 is a stretch to click");
        assertFalse(cut.get(l.station(0, 0.1)), "half a block at the end too");
        // a path's end counts as a side, an untouched path does not
        final Tracing.Layout two = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(1.15, 0, 0)), List.of(new Vec3(0, 5, 0), new Vec3(0.15, 5, 0))), Chiselling.spacing(1));
        final BitSet ends = new BitSet();
        Chiselling.cut(two, ends, new Vec3(0.5, 0, 0), 1, 0.25);
        assertEquals(two.count()[0], ends.cardinality(), "the first whole, the second, short as it is, not");
    }

    // ---- a vein's web ----------------------------------------------------------------------------------------------

    private static List<BlockPos> grown(final int size, final Random random) {
        final List<BlockPos> out = new ArrayList<>(List.of(BlockPos.ZERO));
        final Set<BlockPos> seen = new HashSet<>(out);
        while (out.size() < size) {
            final BlockPos next = out.get(random.nextInt(out.size())).relative(Direction.values()[random.nextInt(6)]);
            if (seen.add(next)) out.add(next);
        }
        out.sort(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        return out;
    }

    @Test
    void anyVeinsWebIsCutWholeByClicks() {
        final Random random = new Random(206);
        int most = 0;
        for (int n = 0; n < 200; n++) {
            final List<BlockPos> v = grown(20 + random.nextInt(29), random);
            final List<Anchor.Face> props = Ideals.sphere(v, Shell.of(v).faces(), 3, v.size() < 35 ? 3 : 4);
            final List<List<Vec3>> paths = new ArrayList<>();
            for (final List<TracePoint> p : WebSource.paths(Web.wrapped(Shell.of(v), v, props, 9, 32).orElseThrow())) paths.add(p.stream().map(TracePoint::at).toList());
            final Tracing.Layout l = Tracing.layout(paths, Chiselling.spacing(1));
            final Vec3[] middles = Tracing.middles(l);
            final BitSet cut = new BitSet();
            int clicks = 0;
            while (cut.cardinality() < l.total()) {
                // anywhere still pale, a little beside the line
                int at = random.nextInt(l.total());
                at = cut.nextClearBit(at) < l.total() ? cut.nextClearBit(at) : cut.nextClearBit(0);
                assertNotNull(Chiselling.cut(l, cut, middles[at], 1, 0.25), "vein " + n + ": a click on an uncut place cuts");
                assertTrue(++clicks < 100, "vein " + n + ": never done");
            }
            most = Math.max(most, clicks);
        }
        assertTrue(most > 20, "control: a web takes many clicks, at most " + most);
    }

    // ---- the state and what is shown -------------------------------------------------------------------------------

    @Test
    void theStateReadsBackAndTheShownLineFitsAStep() {
        final List<List<TracePoint>> paths = new ArrayList<>();
        for (int p = 0; p < 4; p++) {
            final List<TracePoint> pts = new ArrayList<>();
            for (int i = 0; i < 64; i++) pts.add(new TracePoint(new Vec3(i * 0.4, p, (i % 2) * 0.5), new Vec3(0, 1, 0)));
            paths.add(pts);
        }
        final Line.Flat f = Line.Flat.of(paths);
        final ChiselStep.State none = new ChiselStep.State(f.points(), f.counts(), f.faces(), Chiselling.spacing(1), new long[0], 0, List.of());
        final BitSet cut = new BitSet();
        Chiselling.cut(none.layout(), cut, new Vec3(4, 1, 0), 1, 0.25);
        final ChiselStep.State s = new ChiselStep.State(f.points(), f.counts(), f.faces(), none.spacing(), cut.toLongArray(), 1, List.of());
        final ChiselStep.State back = ChiselStep.State.CODEC.parse(NbtOps.INSTANCE, ChiselStep.State.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow()).getOrThrow();
        assertEquals(s.paths(), back.paths());
        assertEquals(s.share(), back.share(), 1e-12);
        assertTrue(s.share() > 0 && s.share() < 0.1);
        assertEquals(1, back.clicks());
        // the most a source may give (256 points) with its cut stations
        cut.set(0, none.layout().total());
        final CompoundTag t = new CompoundTag();
        Line.show(t, Vec3.ZERO, s.paths(), s.faces());
        t.putDouble("spacing", s.spacing());
        t.put("cut", new LongArrayTag(cut.toLongArray()));
        assertTrue(t.sizeInBytes() > 0);
        final int bytes = written(t);
        assertTrue(bytes < dev.acemagex.stint.net.Summary.MAX_SHOWN - 200, bytes + " bytes");
        // and its points come back
        final List<Vec3> first = TraceStep.unpack(((CompoundTag) t.getList("paths", net.minecraft.nbt.Tag.TAG_COMPOUND).get(0)).getByteArray("q"), Vec3.ZERO);
        assertEquals(64, first.size());
        assertEquals(0, first.get(5).distanceTo(s.paths().get(0).get(5)), 0.002);
    }

    private static int written(final CompoundTag t) {
        try {
            final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            net.minecraft.nbt.NbtIo.write(t, new java.io.DataOutputStream(out));
            return out.size();
        } catch (final java.io.IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
    }

    // ---- the trace keeps what is drawn -----------------------------------------------------------------------------

    @Test
    void aPathTracedInShortStrokesIsTracedWhole() {
        // every stroke two samples a hair apart, in no order
        final Tracing.Layout l = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(2, 0, 0))), 0.06);
        final List<Double> places = new ArrayList<>();
        for (double x = 0.01; x < 2; x += 0.05) places.add(x);
        places.add(1.985);
        java.util.Collections.shuffle(places, new Random(7));
        final BitSet covered = new BitSet();
        int before = 0;
        for (final double x : places) {
            final Tracing.Last first = Tracing.judge(l, 0.06, null, new Vec3(x, 0, 0), covered).last();
            Tracing.judge(l, 0.06, first, new Vec3(x + 0.01, 0, 0), covered);
            assertTrue(covered.cardinality() >= before, "nothing traced is ever lost");
            before = covered.cardinality();
        }
        assertEquals(1, Tracing.coverage(l, covered), 1e-12);
    }

    @Test
    void morePiecesThanARibbonHoldsAreJoinedWhereTheyAreNearest() {
        final Tracing.Layout l = Tracing.layout(List.of(List.of(new Vec3(0, 0, 0), new Vec3(30, 0, 0))), 0.1);
        final BitSet covered = new BitSet();
        for (int i = 0; i < 70; i++) covered.set(i * 4);
        covered.set(2);    // one between the first two: the nearest neighbours
        assertEquals(71, Tracing.stretches(l, covered, 0, 100).size());
        final List<int[]> r = Tracing.stretches(l, covered, 0, 64);
        assertEquals(64, r.size());
        assertEquals(0, r.get(0)[0]);
        assertTrue(r.get(0)[1] >= 5, "the closest went first");
        for (int i = covered.nextSetBit(0); i >= 0; i = covered.nextSetBit(i + 1)) {
            final int at = i;
            assertTrue(r.stream().anyMatch(x -> x[0] <= at && at < x[1]), "station " + at + " is drawn");
        }
    }

    @Test
    void theLooksColoursReadInEitherSpellingAndNotInBoth() {
        final ChiselStep.Settings s = read("{ " + PATH + ", \"look\": { \"guide_color\": 5, \"cut_color\": 6 } }").getOrThrow();
        assertEquals(5, s.look().guide());
        assertEquals(6, s.look().cut());
        assertTrue(read("{ " + PATH + ", \"look\": { \"guide_color\": 5, \"guide_colour\": 5 } }").error().isPresent());
        assertTrue(read("{ " + PATH + ", \"look\": { \"cut_color\": 6, \"cut_colour\": 6 } }").error().isPresent());
    }
}
