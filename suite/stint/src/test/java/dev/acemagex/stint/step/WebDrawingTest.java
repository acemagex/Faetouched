package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.scene.RibbonGeometry;
import dev.acemagex.stint.api.TracePoint;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A vein's line, its groove and its light, drawn (0.12.1, B-218): no two pieces ever over each other, since the game
 * draws see-through quads farthest first and two that overlap change places as the viewer moves. Judged on the quads
 * Heddle makes of the drawings, not on the stretches.
 */
class WebDrawingTest {

    private static final ResourceKey<Level> WORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("minecraft:overworld"));
    private static final int GUIDE = 0x90E6D7B0;
    private static final int CUT = 0x66000000;
    private static final int GOLD = 0xFFFFE082;
    private static final float WIDTH = 0.06F;
    private static final float GRAIN = 0.3F;

    /** A quad in the world and its colour. */
    private record Patch(List<Vec3> corners, Vec3 normal, int argb) { }

    private record Line(List<List<Vec3>> paths, List<byte[]> faces, Tracing.Layout layout, List<BlockPos> members) { }

    private static List<BlockPos> grown(final int size, final Random random) {
        final List<BlockPos> out = new ArrayList<>(List.of(BlockPos.ZERO));
        final Set<BlockPos> seen = new HashSet<>(out);
        while (out.size() < size) {
            final BlockPos next = out.get(random.nextInt(out.size())).relative(Direction.values()[random.nextInt(6)]);
            if (seen.add(next)) out.add(next);
        }
        return out;
    }

    /** The web of a grown vein as a client has it: sent as rounded steps from an origin. */
    private static Line web(final Random random) {
        final List<BlockPos> v = grown(20 + random.nextInt(29), random);
        final List<Anchor.Face> props = Ideals.sphere(v, Shell.of(v).faces(), 3, v.size() < 35 ? 3 : 4);
        final List<List<Vec3>> paths = new ArrayList<>();
        final List<byte[]> faces = new ArrayList<>();
        for (final List<TracePoint> p : WebSource.paths(Web.wrapped(Shell.of(v), v, props, 9, 32).orElseThrow())) {
            paths.add(Tracing.unquantise(Tracing.quantise(p.stream().map(TracePoint::at).toList(), Vec3.ZERO), Vec3.ZERO));
            final byte[] f = new byte[p.size()];
            for (int i = 0; i < f.length; i++) f[i] = (byte) Direction.getNearest(p.get(i).normal().x, p.get(i).normal().y, p.get(i).normal().z).get3DDataValue();
            faces.add(f);
        }
        return new Line(paths, faces, Tracing.layout(paths, Chiselling.spacing(1)), v);
    }

    /** The quads Heddle draws of these ribbons, the clear ones left out. */
    private static List<Patch> patches(final List<Drawing> drawings) {
        final List<Patch> out = new ArrayList<>();
        for (final Drawing d : drawings) {
            final Drawing.Ribbon r = (Drawing.Ribbon) d;
            final List<RibbonGeometry.Point> points = r.points().stream().map(p -> (Anchor.Point) p.at()).map(p -> new RibbonGeometry.Point(p.pos(), p.normal().orElseThrow())).toList();
            // marks lie at the ribbon's own height since Heddle 0.19.0
            final List<RibbonGeometry.Quad> up = RibbonGeometry.quads(points, r.width(), r.layer().lift());
            if (r.argb() >>> 24 != 0) add(out, up, r.argb());
            for (final Drawing.Mark m : r.marks()) if (m.argb() >>> 24 != 0) add(out, RibbonGeometry.stretch(up, m.at(), m.at() + m.length()), m.argb());
        }
        return out;
    }

    private static void add(final List<Patch> out, final List<RibbonGeometry.Quad> quads, final int argb) {
        for (final RibbonGeometry.Quad q : quads) {
            final Vec3 n = q.b().subtract(q.a()).cross(q.d().subtract(q.a()));
            if (n.length() > 1e-9) out.add(new Patch(List.of(q.a(), q.b(), q.c(), q.d()), n.normalize(), argb));
        }
    }

    /** The largest area two quads share, looked at along their normal, within a hundredth of a block of one plane. */
    private static double overlap(final List<Patch> patches) {
        double most = 0;
        for (int i = 0; i < patches.size(); i++) {
            for (int k = 0; k < i; k++) most = Math.max(most, shared(patches.get(i), patches.get(k)));
        }
        return most;
    }

    private static double shared(final Patch x, final Patch y) {
        if (Math.abs(x.normal.dot(y.normal)) < 0.999 || Math.abs(x.corners.get(0).subtract(y.corners.get(0)).dot(x.normal)) > 0.01) return 0;
        final Vec3 u = x.corners.get(1).subtract(x.corners.get(0)).normalize();
        final Vec3 v = x.normal.cross(u);
        List<double[]> shape = new ArrayList<>();
        for (final Vec3 c : y.corners) shape.add(new double[] {c.dot(u), c.dot(v)});
        for (int i = 0; i < 4 && !shape.isEmpty(); i++) {
            final Vec3 a = x.corners.get(i);
            final Vec3 b = x.corners.get((i + 1) % 4);
            final double ax = a.dot(u), ay = a.dot(v), dx = b.dot(u) - ax, dy = b.dot(v) - ay;
            final List<double[]> next = new ArrayList<>();
            for (int k = 0; k < shape.size(); k++) {
                final double[] p = shape.get(k);
                final double[] q = shape.get((k + 1) % shape.size());
                final double sp = dx * (p[1] - ay) - dy * (p[0] - ax);
                final double sq = dx * (q[1] - ay) - dy * (q[0] - ax);
                if (sp >= 0) next.add(p);
                if (sp > 0 && sq < 0 || sp < 0 && sq > 0) next.add(new double[] {p[0] + (q[0] - p[0]) * sp / (sp - sq), p[1] + (q[1] - p[1]) * sp / (sp - sq)});
            }
            shape = next;
        }
        double twice = 0;
        for (int k = 0; k < shape.size(); k++) {
            final double[] p = shape.get(k);
            final double[] q = shape.get((k + 1) % shape.size());
            twice += p[0] * q[1] - p[1] * q[0];
        }
        return Math.abs(twice) / 2;
    }

    private static List<Drawing> drawn(final Line l, final BitSet cut, final List<List<double[]>> once) {
        final List<Drawing> out = new ArrayList<>();
        for (int p = 0; p < l.paths.size(); p++) {
            out.addAll(WebDrawing.ribbons(p, WebDrawing.points(WORLD, l.paths.get(p), l.faces.get(p)), WIDTH, WebDrawing.pieces(once.get(p), l.layout, cut, p, CUT, GUIDE), GRAIN));
        }
        return out;
    }

    private static List<List<double[]>> once(final Line l) {
        return WebDrawing.once(l.paths, l.faces, WIDTH * WebDrawing.GROOVE);
    }

    private static List<Drawing> lit(final Line l, final BitSet cut, final List<BlockPos> standing, final double share) {
        final List<List<double[]>> once = once(l);
        final double total = java.util.Arrays.stream(l.layout.lengths()).sum();
        final List<Drawing> out = new ArrayList<>();
        double before = 0;
        for (int p = 0; p < l.paths.size(); p++) {
            final List<double[]> of = WebDrawing.both(once.get(p), WebLight.standing(l.paths.get(p), standing));
            out.addAll(WebDrawing.ribbons(p, WebDrawing.points(WORLD, l.paths.get(p), l.faces.get(p)), WIDTH,
                    WebDrawing.lit(of, l.layout, cut, p, CUT, GUIDE, before, share * total, share >= 1, GOLD), GRAIN));
            before += l.layout.lengths()[p];
        }
        return out;
    }

    private static BitSet some(final Line l, final Random random, final int clicks) {
        final BitSet cut = new BitSet();
        final Vec3[] middles = Tracing.middles(l.layout);
        for (int i = 0; i < clicks; i++) Chiselling.cut(l.layout, cut, middles[random.nextInt(middles.length)], 1, 0.25);
        return cut;
    }

    /** The area two quads may share: the corner of a joint of two bends close together, half the groove's width each way. */
    private static final double SPECK = 0.12 * 0.12 / 4;

    @Test
    void noTwoPiecesOfAChiselledWebLieOverEachOther() {
        final Random random = new Random(218);
        double old = 0;
        for (int n = 0; n < 60; n++) {
            final Line l = web(random);
            final List<List<double[]>> once = once(l);
            for (final int clicks : new int[] {0, 1, 8, 20, 200}) {
                final BitSet cut = some(l, random, clicks);
                final double shared = overlap(patches(drawn(l, cut, once)));
                assertTrue(shared < SPECK, "vein " + n + " after " + clicks + " clicks: two pieces share " + shared);
            }
            // the control: every pass drawn, as 0.11.0 did
            final List<List<double[]>> all = new ArrayList<>();
            for (final double length : l.layout.lengths()) all.add(List.of(new double[] {0, length}));
            old = Math.max(old, overlap(patches(drawn(l, some(l, random, 8), all))));
        }
        assertTrue(old > 10 * SPECK, "control: webs run over themselves, and the judge sees it: " + old);
    }

    @Test
    void noTwoPiecesOfALightLieOverEachOther() {
        final Random random = new Random(219);
        for (int n = 0; n < 40; n++) {
            final Line l = web(random);
            final BitSet cut = some(l, random, random.nextInt(60));
            for (final double share : new double[] {0, 0.01, 0.3, 0.77, 1}) {
                final double shared = overlap(patches(lit(l, cut, l.members, share)));
                assertTrue(shared < SPECK, "vein " + n + " lit " + share + ": two pieces share " + shared);
            }
            final List<BlockPos> half = l.members.subList(0, l.members.size() / 2);
            assertTrue(overlap(patches(lit(l, cut, half, 1))) < SPECK, "vein " + n + " half popped");
        }
    }

    @Test
    void theCutDarkensAndNothingElseDoes() {
        final Random random = new Random(221);
        for (int n = 0; n < 10; n++) {
            final Line l = web(random);
            for (final Drawing d : lit(l, some(l, random, 20), l.members, 0.4)) {
                assertEquals(Blend.TINT, ((Drawing.Ribbon) d).blend());
                for (final Drawing.Mark m : ((Drawing.Ribbon) d).marks()) assertEquals(m.argb() == CUT ? Blend.DARKEN : Blend.TINT, m.blend(), Integer.toHexString(m.argb()));
            }
        }
    }

    @Test
    void everyPlaceOnTheWebIsDrawnInItsColour() {
        final Random random = new Random(220);
        for (int n = 0; n < 40; n++) {
            final Line l = web(random);
            final BitSet cut = some(l, random, 12);
            final List<Patch> patches = patches(drawn(l, cut, once(l)));
            final Vec3[] middles = Tracing.middles(l.layout);
            int wrong = 0;
            for (int i = 0; i < middles.length; i++) {
                final Vec3 at = middles[i];
                final List<Patch> near = patches.stream().filter(x -> away(x, at) < 0.02).toList();
                // of two passes side by side, nearer than the groove is wide, one is drawn
                assertTrue(patches.stream().anyMatch(x -> away(x, at) < 0.13), "vein " + n + ": nothing is drawn at " + at);
                if (!near.isEmpty() && near.stream().noneMatch(x -> x.argb == (cut.get(i(l, at)) ? CUT : GUIDE))) wrong++;
            }
            assertTrue(wrong <= middles.length / 50, "vein " + n + ": " + wrong + " of " + middles.length + " places have the wrong colour");
        }
    }

    /** The station a place belongs to, of two passes the first: the one drawn. */
    private static int i(final Line l, final Vec3 at) {
        final Tracing.Nearest near = Tracing.nearest(l.layout, at);
        return l.layout.station(near.path(), near.along());
    }

    /** How far a place on the surface is from a quad: 0 on it, as the farthest side it is outside of. */
    private static double away(final Patch x, final Vec3 at) {
        double out = Math.max(0, Math.abs(at.subtract(x.corners.get(0)).dot(x.normal)) - 0.01);
        for (int i = 0; i < 4; i++) {
            final Vec3 a = x.corners.get(i);
            final Vec3 side = x.corners.get((i + 1) % 4).subtract(a);
            if (side.length() < 1e-9) continue;
            out = Math.max(out, -x.normal.cross(side.normalize()).dot(at.subtract(a)));
        }
        return out;
    }

    @Test
    void aLegThatRunsBackOverItselfIsDrawnOnce() {
        final byte[] up = {1, 1, 1};
        final List<List<Vec3>> there = List.of(List.of(new Vec3(0, 1, 0), new Vec3(3, 1, 0), new Vec3(1, 1, 0)));
        final List<double[]> one = WebDrawing.once(there, List.of(up), 0.12).get(0);
        assertEquals(1, one.size());
        assertEquals(3, one.get(0)[1], 1e-6, "out, and not back");
        // another path crossing it loses the strip's width, one on another face nothing
        final List<List<Vec3>> cross = List.of(there.get(0), List.of(new Vec3(2, 1, -1), new Vec3(2, 1, 1)));
        final List<double[]> over = WebDrawing.once(cross, List.of(up, up), 0.12).get(1);
        assertEquals(2, over.size());
        assertEquals(0.94, over.get(0)[1], 1e-6);
        assertEquals(1.06, over.get(1)[0], 1e-6);
        assertEquals(1, WebDrawing.once(cross, List.of(up, new byte[] {2, 2}), 0.12).get(1).size());
        final List<List<Vec3>> below = List.of(there.get(0), List.of(new Vec3(2, 0, -1), new Vec3(2, 0, 1)));
        assertEquals(1, WebDrawing.once(below, List.of(up, up), 0.12).get(1).size(), "a block lower is another place");
    }

    @Test
    void morePiecesThanARibbonHoldsAreJoinedAndNeverLaidOverEachOther() {
        final List<WebLight.Stretch> line = new ArrayList<>();
        final List<WebLight.Stretch> groove = new ArrayList<>();
        for (int i = 0; i < 100; i++) (i % 2 == 0 ? line : groove).add(new WebLight.Stretch(i, i + 1 - (i == 51 ? 1e-9 : 0), i % 2 == 0 ? GUIDE : CUT));
        final WebDrawing.Pieces p = WebDrawing.fit(new WebDrawing.Pieces(line, groove, List.of()), 10);
        assertTrue(p.line().size() <= 10 && p.cut().size() <= 10 && p.light().isEmpty());
        final List<WebLight.Stretch> all = new ArrayList<>(p.line());
        all.addAll(p.cut());
        all.sort(java.util.Comparator.comparingDouble(WebLight.Stretch::from));
        double sum = 0;
        for (int i = 0; i < all.size(); i++) {
            sum += all.get(i).to() - all.get(i).from();
            if (i > 0) assertTrue(all.get(i).from() >= all.get(i - 1).to() - 1e-6, "piece " + i + " lies over the one before");
        }
        assertTrue(sum > 98, "what is joined stays drawn: " + sum);
        final WebDrawing.Pieces few = new WebDrawing.Pieces(line.subList(0, 3), groove.subList(0, 3), List.of());
        assertEquals(few, WebDrawing.fit(few, 10));
    }

    @Test
    void theLineLiesAtAHeightOfItsOwnAndTheCutOnlyDarkens() {
        final Line l = web(new Random(1));
        final List<Drawing> drawings = drawn(l, new BitSet(), once(l));
        for (final Drawing d : drawings) {
            final double at = d.layer().lift();
            // what else Stint draws on a vein: spikes' ideal places and answers (MARK), flashes (FILL, DECAL)
            for (final Layer other : List.of(Layer.DECAL, Layer.MARK, Layer.FILL)) assertTrue(Math.abs(other.lift() - at) > 1e-9, other + " lies in the line's plane");
        }
        assertTrue(Scene.of(TargetIdentity.of(ResourceLocation.parse("heddle:block_blob"), WORLD, new TargetId.AtBlock(BlockPos.ZERO))).withDrawings(drawings).drawings().size() == 2 * l.paths.size(),
                "a scene takes them all");
        // black over a pixel takes a share of its light and adds no colour: the rock under it stays the rock
        assertEquals(0, ChiselStep.Look.DEFAULT.cut() & 0xFFFFFF);
        final int alpha = ChiselStep.Look.DEFAULT.cut() >>> 24;
        assertTrue(alpha > 0x40 && alpha < 0xB0, "dark enough to see, not a coat: " + alpha);
    }
}
