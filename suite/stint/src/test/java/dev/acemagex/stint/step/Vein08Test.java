package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.TracePoint;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Stint 0.8.0's vein rules (B-182; docs/api-sketch-0.8.md, sections 1 to 4): the outer shell, the sphere layout, the wrapped web. */
class Vein08Test {

    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");

    private static List<BlockPos> box(final int x, final int y, final int z) {
        final List<BlockPos> out = new ArrayList<>();
        for (int j = 0; j < y; j++) for (int k = 0; k < z; k++) for (int i = 0; i < x; i++) out.add(new BlockPos(i, j, k));
        return out;
    }

    /** A 3 x 3 x 3 cube with its middle left out, and with whatever else is named. */
    private static List<BlockPos> hollow(final BlockPos... without) {
        final List<BlockPos> out = box(3, 3, 3);
        out.remove(new BlockPos(1, 1, 1));
        out.removeAll(List.of(without));
        return out;
    }

    // ---- the outer shell -------------------------------------------------------------------------------------------

    @Test
    void aClosedPocketIsNotOnTheShell() {
        final Shell s = Shell.of(hollow());
        assertFalse(s.outside(new BlockPos(1, 1, 1)), "the pocket");
        assertFalse(s.on(new BlockPos(1, 0, 1), Direction.UP), "the face looking into it");
        assertTrue(s.on(new BlockPos(1, 0, 1), Direction.DOWN), "the same block's outer face");
        assertEquals(54, s.faces().size(), "a 3 x 3 x 3 cube's outside and nothing more");
        assertTrue(s.surface().opaque(new BlockPos(1, 1, 1)), "a path never enters the pocket");
        assertFalse(s.surface().carries(new BlockPos(1, 1, 1)));
    }

    @Test
    void aPocketOpenThroughAFaceIsOnTheShellAndOneOpenAcrossAnEdgeIsNot() {
        // a face of the middle opened: its walls are reached
        assertTrue(Shell.of(hollow(new BlockPos(1, 1, 0))).on(new BlockPos(1, 0, 1), Direction.UP));
        // an edge block gone: it touches the middle only along an edge, so no one gets in
        final Shell edge = Shell.of(hollow(new BlockPos(0, 2, 1)));
        assertFalse(edge.on(new BlockPos(1, 0, 1), Direction.UP));
        assertTrue(edge.on(new BlockPos(0, 1, 1), Direction.UP), "the gap itself is outside");
    }

    @Test
    void theShellOfARodAndOfAFewBlocksIsEveryFaceBesideNoMember() {
        assertEquals(4 * 48 + 2, Shell.of(box(1, 48, 1)).faces().size());
        assertEquals(6, Shell.of(box(1, 1, 1)).faces().size());
        assertEquals(10, Shell.of(box(2, 1, 1)).faces().size());
    }

    @Test
    void whatLooksIntoAPocketIsNoPlaceForAnything() {
        // the six blocks round the middle have an open face only inward once rock stands on every outer side
        final List<BlockPos> members = hollow();
        final Set<BlockPos> m = new HashSet<>(members);
        final java.util.function.Predicate<BlockPos> rock = p -> !m.contains(p) && !p.equals(new BlockPos(1, 1, 1));
        assertTrue(VeinFaces.exposed(m, rock, new BlockPos(1, 0, 1), Direction.UP), "control: the bare rule calls it open");
        assertEquals(List.of(), VeinFaces.exposed(members, rock));
        assertEquals(List.of(), RecallStep.faces(members, rock), "never a flash (the author's answer 110)");
        assertEquals(0, VeinFaces.room(members, rock, 3, 0, 4));
        assertEquals(Optional.of(VeinFaces.Refusal.BURIED), VeinFaces.check(members, rock, new BlockPos(1, 0, 1), Direction.UP, 3, 1, 1, 0, List.of(), null, false));
        assertTrue(Reveal.faces(members, rock).values().stream().allMatch(Set::isEmpty), "never outlined");
        // control: with the rock off one side, that side's nine faces are open and its blocks flash
        final java.util.function.Predicate<BlockPos> dug = p -> rock.test(p) && p.getY() != 3;
        assertEquals(9, VeinFaces.exposed(members, dug).size());
        assertEquals(9, RecallStep.faces(members, dug).size());
    }

    // ---- the sphere layout -----------------------------------------------------------------------------------------

    @Test
    void theDirectionsSpreadOverTheWholeSphere() {
        for (final int n : new int[] {3, 4, 8, 9}) {
            double nearest = Double.MAX_VALUE;
            Vec3 sum = Vec3.ZERO;
            for (int i = 0; i < n; i++) {
                final Vec3 a = Ideals.direction(i, n);
                assertEquals(1, a.length(), 1e-9);
                sum = sum.add(a);
                for (int j = 0; j < i; j++) nearest = Math.min(nearest, a.distanceTo(Ideals.direction(j, n)));
            }
            assertTrue(nearest > 0.7, n + " directions, two only " + nearest + " apart");
            assertTrue(sum.scale(1.0 / n).length() < 0.35, n + " directions lean to one side: " + sum);
        }
        assertEquals(1 - 1.0 / 3, Ideals.direction(0, 3).y, 1e-12);
        assertEquals(-(1 - 1.0 / 3), Ideals.direction(2, 3).y, 1e-12);
    }

    @Test
    void theIdealPlacesReachBothEndsOfALongVeinAndItsBuriedFaces() {
        final List<BlockPos> bar = box(1, 1, 12);
        final List<Anchor.Face> at = Ideals.sphere(bar, Shell.of(bar).faces(), 3, 4);
        assertEquals(4, at.size());
        assertEquals(4, new HashSet<>(at).size(), "each its own cell");
        final double lo = at.stream().mapToDouble(a -> a.world().z).min().orElseThrow();
        final double hi = at.stream().mapToDouble(a -> a.world().z).max().orElseThrow();
        assertTrue(hi - lo > 6, "stretched along the bar, from " + lo + " to " + hi);
        // the layout asks nothing of the world: rock round the whole bar moves no place
        final SetProps.Settings s = settings("{ \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"grid\": 3, \"score\": \"accuracy\", \"layout\": \"sphere\" }");
        assertEquals(at, SetProps.ideals(s, bar, p -> true, 4));
        // control: 0.3.0's layout, the default, finds no face to lie on there
        final SetProps.Settings spread = settings("{ \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"grid\": 3, \"score\": \"accuracy\" }");
        assertEquals(List.of(), SetProps.ideals(spread, bar, p -> true, 4));
        assertEquals(1, Ideals.sphere(bar, Shell.of(bar).faces().subList(0, 1), 1, 4).size(), "no more places than cells");
        // as many places as one block has cells: several want the same one, and each still gets its own
        final List<BlockPos> one = box(1, 1, 1);
        assertEquals(54, new HashSet<>(Ideals.sphere(one, Shell.of(one).faces(), 3, 54)).size(), "no cell twice");
    }

    private static SetProps.Settings settings(final String json) {
        return new SetProps().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "spikes")).getOrThrow();
    }

    @Test
    void anUnknownLayoutIsRefused() {
        assertTrue(new SetProps().settings(new StepSettings(TestEnv.json("{ \"prop\": { \"model\": \"mypack:heddle_prop/spike\" }, \"layout\": \"round\" }"), TestEnv.RULES, S, "spikes"))
                .error().isPresent());
    }

    // ---- the wrapped web -------------------------------------------------------------------------------------------

    private static final double GAP = 32;

    private static List<BlockPos> column() {
        // a base four layers high and a thin tip: what left a side out when the wrap was laid round the members' mean centre
        final List<BlockPos> out = box(5, 4, 4);
        for (int y = 4; y < 15; y++) out.add(new BlockPos(2, y, 2));
        return out;
    }

    private static List<BlockPos> snake() {
        final List<BlockPos> out = new ArrayList<>();
        for (int x = 0; x < 8; x++) out.add(new BlockPos(x, 0, 0));
        for (int z = 1; z < 6; z++) out.add(new BlockPos(7, 0, z));
        for (int y = 1; y < 6; y++) out.add(new BlockPos(7, y, 5));
        return out;
    }

    private static List<BlockPos> ell() {
        final List<BlockPos> out = box(2, 2, 9);
        for (int x = 2; x < 9; x++) for (int y = 0; y < 2; y++) out.add(new BlockPos(x, y, 0));
        return out;
    }

    /** How far the farthest member's middle lies from the web. */
    private static double farthest(final List<BlockPos> members, final List<List<Anchor.Face>> web) {
        final List<List<Vec3>> paths = new ArrayList<>();
        for (final List<Anchor.Face> leg : web) paths.add(leg.stream().map(Anchor.Face::world).toList());
        final Tracing.Layout l = Tracing.layout(paths, 0.2);
        double worst = 0;
        for (final BlockPos m : members) worst = Math.max(worst, Tracing.nearest(l, Vec3.atCenterOf(m)).distance());
        return worst;
    }

    /** Three props bunched on one side, as a player who digs one side and places badly would leave them. */
    private static List<Anchor.Face> bunched(final List<BlockPos> members) {
        final List<VeinFaces.FaceRef> faces = Shell.of(members).faces();
        final List<Anchor.Face> out = new ArrayList<>();
        for (int i = 0; i < 3; i++) out.add(VeinFaces.cell(faces.get(0).pos(), faces.get(0).face(), 3, i, i));
        return out;
    }

    @Test
    void theWebWrapsEveryShapeWhereverTheSpikesAre() {
        for (final List<BlockPos> v : List.of(box(1, 1, 12), box(7, 1, 7), snake(), ell(), column(), box(1, 48, 1), box(4, 4, 4))) {
            final Optional<List<List<Anchor.Face>>> web = Web.wrapped(Shell.of(v), v, bunched(v), 9, 64);
            assertTrue(web.isPresent(), "no web over " + v.size() + " blocks");
            // measured to a block's middle, half a block behind its face
            assertTrue(farthest(v, web.get()) <= 3.0, v.size() + " blocks, one " + farthest(v, web.get()) + " from the web");
        }
        // control: the spikes alone leave the far end of the bar out
        final List<BlockPos> bar = box(1, 1, 12);
        assertTrue(farthest(bar, Web.wrapped(Shell.of(bar), bar, bunched(bar), 0, GAP).orElseThrow()) > 9);
    }

    @Test
    void theWebIsLaidOnTheShellAndIgnoresWhatIsDug() {
        final List<BlockPos> v = hollow();
        final List<List<Anchor.Face>> web = Web.wrapped(Shell.of(v), v, bunched(v), 9, GAP).orElseThrow();
        final Shell shell = Shell.of(v);
        for (final List<Anchor.Face> leg : web) for (final Anchor.Face f : leg) assertTrue(shell.on(f.pos(), f.face()), f + " is not on the outer shell");
        assertEquals(web, Web.wrapped(Shell.of(v), v, bunched(v), 9, GAP).orElseThrow(), "the same every time");
    }

    @Test
    void theLegsRunFromSpikeToSpikeAndCloseTheLoop() {
        final List<BlockPos> v = box(4, 4, 4);
        final List<Anchor.Face> props = Ideals.sphere(v, Shell.of(v).faces(), 3, 4);
        final List<List<Anchor.Face>> legs = Web.wrapped(Shell.of(v), v, props, 9, GAP).orElseThrow();
        assertEquals(4, legs.size());
        assertEquals(props.get(0), legs.get(0).get(0), "begun at the first spike");
        final Set<Anchor.Face> starts = new HashSet<>();
        for (int i = 0; i < legs.size(); i++) {
            final List<Anchor.Face> leg = legs.get(i);
            starts.add(leg.get(0));
            assertEquals(leg.get(leg.size() - 1), legs.get((i + 1) % legs.size()).get(0), "leg " + i + " ends where the next begins");
        }
        assertEquals(new HashSet<>(props), starts, "a leg from every spike");
        // one spike, or none: one leg
        assertEquals(1, Web.wrapped(Shell.of(v), v, props.subList(0, 1), 9, GAP).orElseThrow().size());
        assertEquals(1, Web.wrapped(Shell.of(v), v, List.of(), 9, GAP).orElseThrow().size());
    }

    @Test
    void aJointTooFarLeavesNoWebAndTheSourceFallsBackToTheSpikes() {
        final List<BlockPos> bar = box(1, 1, 24);
        final List<Anchor.Face> near = bunched(bar);
        assertEquals(Optional.empty(), Web.wrapped(Shell.of(bar), bar, near, 9, 2));
        final Optional<List<List<Anchor.Face>>> alone = WebSource.web(Shell.of(bar), bar, near, new WebSource.Settings("spikes", 9, 2));
        assertEquals(Web.wrapped(Shell.of(bar), bar, near, 0, 2), alone, "the web through the spikes alone");
        assertTrue(alone.isPresent());
        // spikes too far apart for that too: no web at all
        final List<Anchor.Face> far = List.of(near.get(0), new Anchor.Face(new BlockPos(0, 0, 23), Direction.UP, 0.5F, 0.5F));
        assertEquals(Optional.empty(), WebSource.web(Shell.of(bar), bar, far, new WebSource.Settings("spikes", 9, 2)));
        assertEquals(Optional.empty(), Web.wrapped(Shell.of(bar), bar, near.subList(0, 1), 0, GAP), "one point joins nothing");
        assertTrue(WebSource.INSTANCE.passesWithoutPaths(new WebSource.Settings("spikes", 9, 2)), "and a trace without one passes");
        assertFalse(PointsSource.INSTANCE.passesWithoutPaths(List.of()), "control: a path written in data does not");
    }

    @Test
    void theTourIsTheShortestOfEveryOrder() {
        final java.util.Random random = new java.util.Random(182);
        for (int n = 0; n < 40; n++) {
            final List<Anchor.Face> pts = new ArrayList<>();
            for (int i = 0; i < 7; i++) pts.add(new Anchor.Face(new BlockPos(random.nextInt(9), random.nextInt(9), random.nextInt(9)), Direction.UP, 0.5F, 0.5F));
            final List<Anchor.Face> tour = Web.tour(pts);
            assertEquals(pts.get(0), tour.get(0));
            assertEquals(shortest(pts, new ArrayList<>(List.of(pts.get(0))), new boolean[] {true, false, false, false, false, false, false}), length(tour), 1e-9);
        }
    }

    private static double length(final List<Anchor.Face> loop) {
        double sum = 0;
        for (int i = 0; i < loop.size(); i++) sum += loop.get(i).world().distanceTo(loop.get((i + 1) % loop.size()).world());
        return sum;
    }

    private static double shortest(final List<Anchor.Face> pts, final List<Anchor.Face> so, final boolean[] used) {
        if (so.size() == pts.size()) return length(so);
        double best = Double.MAX_VALUE;
        for (int i = 1; i < pts.size(); i++) {
            if (used[i]) continue;
            used[i] = true;
            so.add(pts.get(i));
            best = Math.min(best, shortest(pts, so, used));
            so.remove(so.size() - 1);
            used[i] = false;
        }
        return best;
    }

    // ---- the web as a trace's paths --------------------------------------------------------------------------------

    @Test
    void aLongLegIsCutIntoPathsThatShareTheirEnds() {
        final List<Anchor.Face> leg = new ArrayList<>();
        for (int i = 0; i < 130; i++) leg.add(new Anchor.Face(new BlockPos(i, 0, 0), Direction.UP, 0.5F, 0.5F));
        final List<List<TracePoint>> paths = WebSource.paths(List.of(leg, leg.subList(0, 2)));
        assertEquals(List.of(64, 64, 4, 2), paths.stream().map(List::size).toList());
        assertEquals(paths.get(0).get(63), paths.get(1).get(0));
        assertEquals(new Vec3(0, 1, 0), paths.get(0).get(0).normal());
    }

    /** Draws a stroke along each path, a sample every twentieth of a block (a block a second at Heddle's 20 samples), and answers the coverage. */
    private static double traced(final List<List<Vec3>> paths, final double tolerance) {
        final Tracing.Layout l = Tracing.layout(paths, tolerance);
        final BitSet covered = new BitSet();
        for (final List<Vec3> p : paths) {
            Tracing.Last last = null;
            for (int i = 1; i < p.size(); i++) {
                final int n = Math.max(1, (int) Math.ceil(p.get(i).distanceTo(p.get(i - 1)) / 0.05));
                for (int k = 0; k <= n; k++) last = Tracing.judge(l, tolerance, last, p.get(i - 1).lerp(p.get(i), k / (double) n), covered).last();
            }
        }
        return Tracing.coverage(l, covered);
    }

    @Test
    void everyWebCanBeTracedToItsEnd() {
        // legs run over the same faces on a thin vein: what is one line to the eye is covered on both
        for (final List<BlockPos> v : List.of(box(1, 1, 1), box(1, 1, 12), box(7, 1, 7), snake(), ell(), column(), box(4, 4, 4))) {
            for (final List<Anchor.Face> props : List.of(bunched(v), Ideals.sphere(v, Shell.of(v).faces(), 3, 4))) {
                final List<List<Vec3>> paths = new ArrayList<>();
                for (final List<TracePoint> p : WebSource.paths(Web.wrapped(Shell.of(v), v, props, 9, GAP).orElseThrow())) paths.add(p.stream().map(TracePoint::at).toList());
                assertTrue(traced(paths, 0.2) > 0.98, v.size() + " blocks: only " + traced(paths, 0.2) + " can be covered");
            }
        }
        // the rule at its barest: two paths on one line, the second the other way and out of step
        final List<Vec3> line = List.of(new Vec3(0, 0, 0), new Vec3(3, 0, 0));
        final List<Vec3> back = List.of(new Vec3(3.07, 0, 0), new Vec3(0, 0, 0));
        final Tracing.Layout l = Tracing.layout(List.of(line, back), 0.2);
        final BitSet covered = new BitSet();
        Tracing.Last last = null;
        for (double x = 0; x <= 1.5; x += 0.1) last = Tracing.judge(l, 0.2, last, new Vec3(x, 0, 0), covered).last();
        assertEquals(0.5, Tracing.coverage(l, covered), 0.07, "half of each, and no more");
        // control: a path a block away is not touched
        final Tracing.Layout apart = Tracing.layout(List.of(line, List.of(new Vec3(0, 1, 0), new Vec3(3, 1, 0))), 0.2);
        final BitSet one = new BitSet();
        last = null;
        for (double x = 0; x <= 3; x += 0.1) last = Tracing.judge(apart, 0.2, last, new Vec3(x, 0, 0), one).last();
        assertEquals(0.5, Tracing.coverage(apart, one), 1e-9);
    }

    /** A vein grown face to face from one block, as {@code /vein} and Lode grow them. */
    private static List<BlockPos> grown(final int size, final java.util.Random random) {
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
    void everyLegOfAnyVeinIsFinishedInOneStrokeFromEitherEndWhateverIsDoneBeforeIt() {
        // a leg that shares its line with one already finished is the hard case
        final java.util.Random random = new java.util.Random(182);
        int shared = 0;
        for (int n = 0; n < 300; n++) {
            final List<BlockPos> v = grown(20 + random.nextInt(21), random);
            final List<Anchor.Face> props = Ideals.sphere(v, Shell.of(v).faces(), 3, v.size() < 35 ? 3 : 4);
            final Optional<List<List<Anchor.Face>>> web = Web.wrapped(Shell.of(v), v, props, 9, GAP);
            assertTrue(web.isPresent(), "no web over vein " + n);
            final List<List<Vec3>> paths = new ArrayList<>();
            for (final List<TracePoint> p : WebSource.paths(web.get())) paths.add(p.stream().map(TracePoint::at).toList());
            final Tracing.Layout l = Tracing.layout(paths, 0.2);
            for (int leg = 0; leg < paths.size(); leg++) {
                for (final boolean back : new boolean[] {false, true}) {
                    final BitSet covered = new BitSet();
                    covered.set(0, l.total());
                    covered.clear(l.first()[leg], l.first()[leg] + l.count()[leg]);
                    final List<Vec3> stroke = new ArrayList<>(paths.get(leg));
                    if (back) java.util.Collections.reverse(stroke);
                    Tracing.Last last = null;
                    for (int i = 1; i < stroke.size(); i++) {
                        final int cut = Math.max(1, (int) Math.ceil(stroke.get(i).distanceTo(stroke.get(i - 1)) / 0.05));
                        for (int k = 0; k <= cut; k++) {
                            last = Tracing.judge(l, 0.2, last, stroke.get(i - 1).lerp(stroke.get(i), k / (double) cut), covered).last();
                            if (last != null && last.path() != leg) shared++;
                        }
                    }
                    assertTrue(covered.get(l.first()[leg], l.first()[leg] + l.count()[leg]).cardinality() >= 0.9 * l.count()[leg] - 1e-9, "vein " + n + ", leg " + leg);
                }
            }
        }
        assertTrue(shared > 0, "control: some samples fall on another leg's line");
    }

    @Test
    void aSpikeDrivenInStaysHomeWhateverAReloadAsks() {
        final HammerStep.Settings one = hammer("{ \"props\": \"spikes\" }").getOrThrow();
        final HammerStep.Settings three = hammer("{ \"props\": \"spikes\", \"blows\": 3 }").getOrThrow();
        final HammerStep.State struck = new HammerStep.State(java.util.Map.of()).struck("p0");
        final dev.acemagex.heddle.api.PropLine set = dev.acemagex.heddle.api.PropLine.of("p0", new dev.acemagex.heddle.api.PropModel.Model(ResourceLocation.parse("mypack:heddle_prop/spike")),
                new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F), dev.acemagex.heddle.api.PropPose.DEFAULT, "struck");
        final dev.acemagex.heddle.api.PropLine driven = set.changeTo(HammerStep.HOME, set.pose(), 0, 1, dev.acemagex.heddle.api.Ease.LINEAR);
        assertTrue(HammerStep.home(driven, struck, one));
        assertTrue(HammerStep.home(driven, struck, three), "the client offers no volume on it, so it may ask for no more blows");
        assertFalse(HammerStep.home(set, struck, three));
        assertTrue(HammerStep.home(set, struck, one), "a reload that asks for fewer");
    }

    @Test
    void theWebSourceReadsItsSettings() {
        final WebSource.Settings d = (WebSource.Settings) WebSource.INSTANCE.settings(json("{ \"along\": \"spikes\" }")).getOrThrow();
        assertEquals(new WebSource.Settings("spikes", 9, 32), d);
        assertEquals(0, ((WebSource.Settings) WebSource.INSTANCE.settings(json("{ \"along\": \"spikes\", \"wrap\": 0 }")).getOrThrow()).wrap());
        for (final String bad : List.of("{ }", "{ \"along\": \"spikes\", \"wrap\": 10 }", "{ \"along\": \"spikes\", \"wrap\": -1 }", "{ \"along\": \"spikes\", \"max_gap\": 0 }", "{ \"along\": \"spikes\", \"turns\": 1 }")) {
            assertTrue(WebSource.INSTANCE.settings(json(bad)).error().isPresent(), bad);
        }
    }

    private static JsonObject json(final String s) {
        return TestEnv.json(s);
    }

    // ---- the hammer ------------------------------------------------------------------------------------------------

    private static com.mojang.serialization.DataResult<HammerStep.Settings> hammer(final String s) {
        return new HammerStep().settings(new StepSettings(TestEnv.json(s), TestEnv.RULES, S, "hammer"));
    }

    @Test
    void theHammerReadsItsSettings() {
        final HammerStep.Settings s = hammer("{ \"props\": \"spikes\" }").getOrThrow();
        assertEquals(new HammerStep.Settings("spikes", Optional.empty(), 1, 0.35, 8, Optional.empty(), Optional.empty(), Optional.empty(), false), s);
        assertEquals(3, hammer("{ \"props\": \"spikes\", \"blows\": 3 }").getOrThrow().blows());
        for (final String bad : List.of("{ }", "{ \"props\": \"spikes\", \"blows\": 0 }", "{ \"props\": \"spikes\", \"blows\": 9 }", "{ \"props\": \"spikes\", \"tool\": \"pickaxe\" }",
                "{ \"props\": \"spikes\", \"tool\": { } }", "{ \"props\": \"spikes\", \"tool\": { \"tag\": \"a:b\" } }", "{ \"props\": \"spikes\", \"order\": \"set\" }")) {
            assertTrue(hammer(bad).error().isPresent(), bad);
        }
    }

    @Test
    void eachSpikeCountsItsOwnBlows() {
        final HammerStep.State none = new HammerStep.State(java.util.Map.of());
        final HammerStep.State two = none.struck("p0").struck("p1").struck("p0");
        assertEquals(0, none.of("p0"));
        assertEquals(2, two.of("p0"));
        assertEquals(1, two.of("p1"));
        final var tag = HammerStep.State.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, two).getOrThrow();
        assertEquals(two, HammerStep.State.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow());
        assertNotEquals(none, two);
    }

    @Test
    void theSplitAtTheCentreReadsInEitherSpelling() {
        for (final String at : List.of("centre", "center")) {
            final String json = "{ \"props\": \"spikes\", \"effect_at\": \"" + at + "\" }";
            assertTrue(new HammerStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "hammer")).getOrThrow().effectAtCentre(), at);
            assertTrue(new Drive().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "drive")).getOrThrow().effectAtCentre(), at);
        }
    }
}
