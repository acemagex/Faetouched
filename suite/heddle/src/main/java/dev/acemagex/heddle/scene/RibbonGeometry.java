package dev.acemagex.heddle.scene;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * A ribbon's quads (H6; suite/heddle/docs/scenes-props-and-drawings.md), worked out from its points' places and normals: pure, so the
 * client draws from it and a plain test checks it. Internal.
 *
 * <ul>
 * <li><b>Corners:</b> two consecutive points within {@link #SAME} of each other with normals apart; the strip into the
 * corner is shortened by the lift when the next normal points against the incoming direction (concave) and lengthened
 * when along it (convex), the strip out of it the opposite way (the drawing trial's rule, seen in the game).</li>
 * <li><b>Bends on one surface</b> (a traced stroke): the two strips share a mitred joint, its half-width clamped to twice
 * the ribbon's, so translucent quads never overlap; a ribbon that turns
 * back on itself has no joint there, and its strips lie on each other.</li>
 * <li><b>Marks:</b> stretches by distance along the ribbon (its points' raw distances), cut from the same quads, so
 * they are trimmed at corners as the ribbon is.</li>
 * </ul>
 */
public final class RibbonGeometry {

    /** Two points this close are one place (float u and v from two faces differ in their last bits). */
    public static final double SAME = 1e-3;

    /** The sum of two strips' unit sides under which they run back on each other (a turn of more than about 174 degrees). */
    private static final double TURN_BACK = 0.1;

    private RibbonGeometry() {
    }

    /** A point of the ribbon in the world: its place and the unit normal of the surface it lies on. */
    public record Point(Vec3 at, Vec3 normal) { }

    /** One quad: four corners in order around it, and the stretch of the ribbon it covers (from, to, in blocks). */
    public record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double from, double to) { }

    /** A straight piece between two points on one surface, before lifting. */
    private record Seg(Vec3 a, Vec3 b, Vec3 n, Vec3 dir, double from, double to) { }

    /** The ribbon's quads, {@code width} wide, lifted by {@code lift} along each surface's normal. */
    public static List<Quad> quads(final List<Point> points, final double width, final double lift) {
        final List<Seg> segs = segments(points);
        final List<Quad> out = new ArrayList<>(segs.size());
        final double half = width / 2;
        for (int i = 0; i < segs.size(); i++) {
            final Seg s = segs.get(i);
            final Seg prev = i > 0 ? segs.get(i - 1) : null;
            final Seg next = i + 1 < segs.size() ? segs.get(i + 1) : null;
            Vec3 a = s.a;
            Vec3 b = s.b;
            Vec3 sideA = side(s, half);
            Vec3 sideB = sideA;
            if (prev != null && joined(prev, s)) {
                if (sameSurface(prev, s)) {
                    sideA = mitre(prev, s, half, sideA);
                } else {
                    a = a.subtract(s.dir.scale(lift * cornerSign(prev, s)));
                }
            }
            if (next != null && joined(s, next)) {
                if (sameSurface(s, next)) {
                    sideB = mitre(s, next, half, sideB);
                } else {
                    b = b.add(s.dir.scale(lift * cornerSign(s, next)));
                }
            }
            final Vec3 up = s.n.scale(lift);
            out.add(new Quad(a.subtract(sideA).add(up), b.subtract(sideB).add(up), b.add(sideB).add(up), a.add(sideA).add(up), s.from, s.to));
        }
        return out;
    }

    /** The stretch from {@code from} to {@code to} (blocks along the ribbon) cut from its quads. */
    public static List<Quad> stretch(final List<Quad> quads, final double from, final double to) {
        final List<Quad> out = new ArrayList<>();
        for (final Quad q : quads) {
            final double lo = Math.max(from, q.from);
            final double hi = Math.min(to, q.to);
            if (hi <= lo) continue;
            final double len = q.to - q.from;
            final double t0 = len <= 0 ? 0 : (lo - q.from) / len;
            final double t1 = len <= 0 ? 1 : (hi - q.from) / len;
            out.add(new Quad(q.a.lerp(q.b, t0), q.a.lerp(q.b, t1), q.d.lerp(q.c, t1), q.d.lerp(q.c, t0), lo, hi));
        }
        return out;
    }

    /** The ribbon's length along its points. */
    public static double length(final List<Point> points) {
        double sum = 0;
        for (int i = 1; i < points.size(); i++) sum += points.get(i - 1).at.distanceTo(points.get(i).at);
        return sum;
    }

    private static List<Seg> segments(final List<Point> points) {
        final List<Seg> segs = new ArrayList<>();
        double along = 0;
        for (int i = 1; i < points.size(); i++) {
            final Point p = points.get(i - 1);
            final Point q = points.get(i);
            final double len = p.at.distanceTo(q.at);
            if (len <= SAME) continue;   // a corner (two normals at one place) or a repeat: no strip of its own
            segs.add(new Seg(p.at, q.at, p.normal, q.at.subtract(p.at).scale(1 / len), along, along + len));
            along += len;
        }
        return segs;
    }

    private static boolean joined(final Seg x, final Seg y) {
        return x.b.distanceTo(y.a) <= SAME;
    }

    private static boolean sameSurface(final Seg x, final Seg y) {
        return x.n.dot(y.n) > 0.999;
    }

    /** -1 at a concave corner (the next surface faces back along the way in), +1 at a convex one. */
    private static double cornerSign(final Seg in, final Seg out) {
        return in.dir.dot(out.n) < 0 ? -1 : 1;
    }

    private static Vec3 side(final Seg s, final double half) {
        final Vec3 c = s.n.cross(s.dir);
        final double l = c.length();
        return l < 1e-9 ? Vec3.ZERO : c.scale(half / l);
    }

    /** The shared joint of two strips on one surface: along the bisector of their sides, as far as keeps the width, at most twice it; the
     * strip's own side where the ribbon turns back on itself: the two then have opposite sides and no joint to share. */
    private static Vec3 mitre(final Seg x, final Seg y, final double half, final Vec3 own) {
        final Vec3 s1 = side(x, 1);
        final Vec3 s2 = side(y, 1);
        final Vec3 sum = s1.add(s2);
        final double l = sum.length();
        if (l < TURN_BACK) return own;
        final Vec3 m = sum.scale(1 / l);
        final double cos = Math.max(0.5, m.dot(s1));
        return m.scale(half / cos);
    }
}
