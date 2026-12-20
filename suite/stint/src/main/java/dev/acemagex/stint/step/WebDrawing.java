package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * How a chiselled line and its light are drawn, pure (0.12.1, B-218): every bit of surface once, in one colour. Heddle's
 * ribbons are see-through, and before Heddle 0.19.0 of two that lay over each other the upper one changed as the viewer
 * moved: the author saw the pale line through the cut, coming and going. An order kept still mixes the colours of
 * see-through strips. So the stretches never lie over each other: uncut, cut and lit are cut from the line side by side,
 * and where the line runs over itself (a web's leg often goes out and back) only its first pass is drawn.
 *
 * <p>Each path has two ribbons, clear but for their marks: the line, and the groove, {@link #GROOVE} times as wide, which
 * holds the cut stretches, which darken their surface ({@link Blend#DARKEN}), and the lit ones. Both lie on
 * {@link Layer#RIBBON}, as a trace's guide does: a sequence with an open trace after a chisel on one web would draw both
 * there, one over the other (no sequence of the pack has two lines).
 */
public final class WebDrawing {

    /** How many times as wide as the line a cut stretch is. */
    public static final float GROOVE = 2;
    /** Nothing drawn: the ribbon under the marks. */
    static final int CLEAR = 0;
    /** Two stretches lie on one surface when their planes are this near (shown points are rounded to 1/512 of a block). */
    private static final double PLANE = 0.01;
    /** A bit of line shorter than this is not drawn. */
    private static final double CRUMB = 0.01;

    private WebDrawing() {
    }

    /** One path's stretches: the line's, and the groove's, cut and lit. */
    public record Pieces(List<WebLight.Stretch> line, List<WebLight.Stretch> cut, List<WebLight.Stretch> light) {

        public static final Pieces NONE = new Pieces(List.of(), List.of(), List.of());

        /** The line's marks. */
        public List<Drawing.Mark> lineMarks() {
            return marks(line, Blend.TINT, 0);
        }

        /** The groove's marks: the light laid on, the cut darkening, unevenly by {@code grain} (0.13.0). */
        public List<Drawing.Mark> grooveMarks(final float grain) {
            final List<Drawing.Mark> out = new ArrayList<>(marks(light, Blend.TINT, 0));
            out.addAll(marks(cut, Blend.DARKEN, grain));
            return out;
        }
    }

    public static String lineKey(final int path) {
        return "web." + path;
    }

    public static String grooveKey(final int path) {
        return "cut." + path;
    }

    // ---- which stretches ------------------------------------------------------------------------------------------

    /** A piece of a path between two points, on the surface of its first. */
    private record Seg(int path, Vec3 a, Vec3 b, Vec3 n, Vec3 dir, double from, double to) { }

    /**
     * Each path's stretches that no earlier stretch lies over, for strips {@code width} wide, in order. The joint of a
     * bend is the two strips' own (Heddle mitres it) and is kept, unless the line turns back on itself.
     */
    public static List<List<double[]>> once(final List<List<Vec3>> paths, final List<byte[]> faces, final double width) {
        final List<List<double[]>> out = new ArrayList<>();
        final List<Seg> segs = new ArrayList<>();
        final List<List<double[]>> kept = new ArrayList<>();
        for (int p = 0; p < paths.size(); p++) {
            final List<Vec3> path = paths.get(p);
            final List<double[]> of = new ArrayList<>();
            double along = 0;
            for (int i = 1; i < path.size(); i++) {
                final Vec3 a = path.get(i - 1);
                final Vec3 b = path.get(i);
                final double length = a.distanceTo(b);
                if (length < 1e-9) continue;
                final Seg s = new Seg(p, a, b, normal(faces.get(p), i - 1), b.subtract(a).scale(1 / length), along, along + length);
                along += length;
                List<double[]> left = List.of(new double[] {0, length});
                for (int k = 0; k < segs.size() && !left.isEmpty(); k++) {
                    final Seg e = segs.get(k);
                    if (e.path == p && s.from - e.to < 2 * width && s.dir.dot(e.dir) > -0.5) continue;
                    for (final double[] t : kept.get(k)) {
                        final double[] under = under(s, e, t, width / 2);
                        if (under != null) left = without(left, under);
                    }
                }
                left = left.stream().filter(t -> t[1] - t[0] >= Math.min(CRUMB, length / 2)).toList();
                segs.add(s);
                kept.add(left);
                for (final double[] t : left) join(of, s.from + t[0], s.from + t[1]);
            }
            out.add(of);
        }
        return out;
    }

    private static void join(final List<double[]> to, final double from, final double end) {
        final double[] last = to.isEmpty() ? null : to.get(to.size() - 1);
        if (last != null && from - last[1] < 1e-6) last[1] = end;
        else to.add(new double[] {from, end});
    }

    /** Where along {@code s} the strip of {@code e}, from {@code t[0]} to {@code t[1]} along it, lies over s's; null for nowhere. */
    private static double[] under(final Seg s, final Seg e, final double[] t, final double half) {
        if (Math.abs(e.a.subtract(s.a).dot(s.n)) > PLANE) return null;
        final Vec3 side = s.n.cross(s.dir);
        final Vec3 across = e.n.cross(e.dir).scale(half);
        final Vec3 from = e.a.add(e.dir.scale(t[0])).subtract(s.a);
        final Vec3 to = e.a.add(e.dir.scale(t[1])).subtract(s.a);
        List<double[]> shape = new ArrayList<>();
        for (final Vec3 v : List.of(from.subtract(across), to.subtract(across), to.add(across), from.add(across))) shape.add(new double[] {v.dot(s.dir), v.dot(side)});
        shape = clip(clip(clip(clip(shape, 0, 1, 0), 0, -1, -s.a.distanceTo(s.b)), 1, 1, -half), 1, -1, -half);
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        double flat = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        for (final double[] v : shape) {
            lo = Math.min(lo, v[0]);
            hi = Math.max(hi, v[0]);
            flat = Math.min(flat, v[1]);
            high = Math.max(high, v[1]);
        }
        // strips that only touch lie side by side, and one on a face at right angles has no width here
        return hi - lo > 1e-4 && high - flat > 1e-4 ? new double[] {lo, hi} : null;
    }

    /** A convex shape's part where {@code sign * v[axis] >= least}. */
    private static List<double[]> clip(final List<double[]> shape, final int axis, final int sign, final double least) {
        final List<double[]> out = new ArrayList<>();
        for (int i = 0; i < shape.size(); i++) {
            final double[] a = shape.get(i);
            final double[] b = shape.get((i + 1) % shape.size());
            final double da = sign * a[axis] - least;
            final double db = sign * b[axis] - least;
            if (da >= 0) out.add(a);
            if (da > 0 && db < 0 || da < 0 && db > 0) {
                final double t = da / (da - db);
                out.add(new double[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t});
            }
        }
        return out;
    }

    private static List<double[]> without(final List<double[]> list, final double[] hole) {
        final List<double[]> out = new ArrayList<>();
        for (final double[] t : list) {
            if (hole[1] <= t[0] || hole[0] >= t[1]) {
                out.add(t);
                continue;
            }
            if (hole[0] > t[0]) out.add(new double[] {t[0], hole[0]});
            if (hole[1] < t[1]) out.add(new double[] {hole[1], t[1]});
        }
        return out;
    }

    /** The parts two lists of stretches share, each list in order. */
    public static List<double[]> both(final List<double[]> x, final List<double[]> y) {
        final List<double[]> out = new ArrayList<>();
        for (final double[] a : x) {
            for (final double[] b : y) {
                final double from = Math.max(a[0], b[0]);
                final double to = Math.min(a[1], b[1]);
                if (to > from + 1e-6) out.add(new double[] {from, to});
            }
        }
        return out;
    }

    /** A path's stretches, uncut on the line and cut in the groove, with no light on it. */
    public static Pieces pieces(final List<double[]> drawn, final Tracing.Layout layout, final BitSet cut, final int path, final int cutColour, final int guide) {
        return fit(unlit(drawn, layout, cut, path, cutColour, guide, -1), Drawing.Ribbon.MAX_MARKS);
    }

    /** As {@link #pieces}, of what lies past {@code front} along the path. */
    private static Pieces unlit(final List<double[]> drawn, final Tracing.Layout layout, final BitSet cut, final int path, final int cutColour, final int guide, final double front) {
        final List<double[]> ahead = new ArrayList<>();
        for (final double[] t : drawn) if (t[1] > front) ahead.add(new double[] {Math.max(t[0], front), t[1]});
        final List<WebLight.Stretch> groove = new ArrayList<>();
        final List<WebLight.Stretch> line = new ArrayList<>();
        // told apart by which they are, so a file may give both one colour
        for (final WebLight.Stretch s : WebLight.cut(ahead, layout, cut, path, 1, 0)) {
            (s.argb() == 1 ? groove : line).add(new WebLight.Stretch(s.from(), s.to(), s.argb() == 1 ? cutColour : guide));
        }
        return new Pieces(line, groove, List.of());
    }

    /**
     * As {@link #pieces}, with a light whose front is {@code front} blocks along the whole line, this path starting
     * {@code before} along it: behind the front the light alone, past it what was there.
     */
    public static Pieces lit(final List<double[]> drawn, final Tracing.Layout layout, final BitSet cut, final int path, final int cutColour, final int guide,
                             final double before, final double front, final boolean over, final int light) {
        final Pieces rest = unlit(drawn, layout, cut, path, cutColour, guide, over ? Double.MAX_VALUE : front - before);
        return fit(new Pieces(rest.line, rest.cut, WebLight.lit(drawn, before, front, over, light)), Drawing.Ribbon.MAX_MARKS);
    }

    private static final int LINE = 0;
    private static final int CUT = 1;
    private static final int LIGHT = 2;

    /** A stretch of one of the three kinds. */
    private record Piece(double from, double to, int argb, int kind) {
        boolean groove() {
            return kind != LINE;
        }

        double length() {
            return to - from;
        }
    }

    /** Whether the pieces either side of one are of one kind and colour and touch it, so that it can be theirs. */
    private static boolean between(final List<Piece> all, final int i) {
        if (i == 0 || i + 1 >= all.size()) return false;
        final Piece l = all.get(i - 1);
        final Piece r = all.get(i + 1);
        return l.kind == r.kind && l.argb == r.argb && all.get(i).from - l.to < 1e-6 && r.from - all.get(i).to < 1e-6;
    }

    /**
     * No more stretches on the line or in the groove than a ribbon holds: past that the shortest between two of one kind goes to them,
     * or, with none such left, the shortest is left out; so nothing ever lies over another and nothing long is lost.
     */
    static Pieces fit(final Pieces p, final int most) {
        if (p.line.size() <= most && p.cut.size() + p.light.size() <= most) return p;
        final List<Piece> all = new ArrayList<>();
        p.line.forEach(s -> all.add(new Piece(s.from(), s.to(), s.argb(), LINE)));
        p.cut.forEach(s -> all.add(new Piece(s.from(), s.to(), s.argb(), CUT)));
        p.light.forEach(s -> all.add(new Piece(s.from(), s.to(), s.argb(), LIGHT)));
        all.sort(java.util.Comparator.comparingDouble(Piece::from));
        while (all.stream().filter(Piece::groove).count() > most || all.stream().filter(x -> !x.groove()).count() > most) {
            int least = 0;
            for (int i = 1; i < all.size(); i++) {
                final boolean x = between(all, i);
                if (x != between(all, least) ? x : all.get(i).length() < all.get(least).length()) least = i;
            }
            if (between(all, least)) {
                final Piece l = all.get(least - 1);
                all.set(least - 1, new Piece(l.from, all.get(least + 1).to, l.argb, l.kind));
                all.remove(least + 1);
            }
            all.remove(least);
        }
        final List<List<WebLight.Stretch>> out = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (final Piece x : all) out.get(x.kind).add(new WebLight.Stretch(x.from, x.to, x.argb));
        return new Pieces(out.get(LINE), out.get(CUT), out.get(LIGHT));
    }

    // ---- as Heddle's drawings -------------------------------------------------------------------------------------

    /** A path's two ribbons with these stretches on them. */
    public static List<Drawing> ribbons(final int path, final List<RibbonPoint> points, final float width, final Pieces p, final float grain) {
        return List.of(new Drawing.Ribbon(lineKey(path), points, width, CLEAR, p.lineMarks(), Layer.RIBBON),
                new Drawing.Ribbon(grooveKey(path), points, Math.min(2, width * GROOVE), CLEAR, p.grooveMarks(grain), Layer.RIBBON));
    }

    private static List<Drawing.Mark> marks(final List<WebLight.Stretch> stretches, final Blend blend, final float grain) {
        return stretches.stream().map(s -> new Drawing.Mark((float) s.from(), (float) Math.min(1e6, s.to() - s.from()), s.argb(), blend, grain)).toList();
    }

    /** A path's ribbon points: free points with their faces' normals (up where the server could not tell). */
    public static List<RibbonPoint> points(final ResourceKey<Level> dimension, final List<Vec3> path, final byte[] faces) {
        final List<RibbonPoint> out = new ArrayList<>();
        for (int i = 0; i < path.size() && out.size() < Drawing.Ribbon.MAX_POINTS; i++) {
            out.add(new RibbonPoint(new Anchor.Point(dimension, path.get(i), Optional.of(normal(faces, i)))));
        }
        return out;
    }

    private static Vec3 normal(final byte[] faces, final int i) {
        final int f = i < faces.length ? faces[i] : 6;
        return Vec3.atLowerCornerOf((f >= 0 && f < 6 ? Direction.from3DDataValue(f) : Direction.UP).getNormal());
    }
}
