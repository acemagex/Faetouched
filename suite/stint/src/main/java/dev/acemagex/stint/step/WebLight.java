package dev.acemagex.stint.step;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * What a line shows while a {@code finish} runs, pure (0.11.0, docs/api-sketch-0.11.md, section 4): the stretches on
 * blocks still standing, how far the light has come along all the paths end to end, and each path's stretches in their
 * colours. The client half draws what this gives.
 */
public final class WebLight {

    /** A line point this near a standing block's cube is on it. */
    private static final double ON = 0.05;
    /** The light's head: this much of the line behind its front is lighter than the rest. */
    public static final double HEAD = 0.75;

    private WebLight() {
    }

    /** A stretch of one path, in blocks along it. */
    public record Stretch(double from, double to, int argb) { }

    /** The stretches of a path that lie on a standing block, in order, none touching the next. */
    public static List<double[]> standing(final List<Vec3> path, final Collection<BlockPos> members) {
        final List<double[]> found = new ArrayList<>();
        double before = 0;
        for (int i = 1; i < path.size(); i++) {
            final Vec3 a = path.get(i - 1);
            final Vec3 b = path.get(i);
            final double length = a.distanceTo(b);
            for (final BlockPos m : members) {
                final double[] t = {0, 1};
                if (inside(a.x, b.x, m.getX(), t) && inside(a.y, b.y, m.getY(), t) && inside(a.z, b.z, m.getZ(), t)) {
                    found.add(new double[] {before + t[0] * length, before + t[1] * length});
                }
            }
            before += length;
        }
        found.sort(Comparator.comparingDouble(x -> x[0]));
        final List<double[]> out = new ArrayList<>();
        for (final double[] s : found) {
            final double[] last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && s[0] <= last[1] + 1e-6) last[1] = Math.max(last[1], s[1]);
            else if (s[1] > s[0]) out.add(s);
        }
        return out;
    }

    /** Narrows {@code t} to where a piece from {@code a} to {@code b} lies within a block's side on one axis; false when nowhere. */
    private static boolean inside(final double a, final double b, final int block, final double[] t) {
        final double lo = block - ON;
        final double hi = block + 1 + ON;
        final double d = b - a;
        if (Math.abs(d) < 1e-9) return a >= lo && a <= hi;
        final double at = (lo - a) / d;
        final double to = (hi - a) / d;
        t[0] = Math.max(t[0], Math.min(at, to));
        t[1] = Math.min(t[1], Math.max(at, to));
        return t[0] <= t[1];
    }

    /** How far along all the paths the light's front is at a game time: none of it before it starts, all of it once it has run. */
    public static double front(final double total, final long start, final int ticks, final double now) {
        if (now < start) return 0;
        return ticks <= 0 || now >= start + ticks ? total : total * (now - start) / ticks;
    }

    /**
     * The lit stretches of a path that starts {@code before} blocks along the whole line, with the front {@code front} along
     * it: the colour, and the head lighter while the light still runs ({@code over} false).
     */
    public static List<Stretch> lit(final List<double[]> standing, final double before, final double front, final boolean over, final int argb) {
        final double to = front - before;
        final double head = over ? to : to - HEAD;
        final List<Stretch> out = new ArrayList<>();
        for (final double[] s : standing) {
            add(out, s[0], Math.min(s[1], head), argb);
            add(out, Math.max(s[0], head), Math.min(s[1], to), lighter(argb));
        }
        return out;
    }

    /** A path's standing stretches, the cut ones and the uncut ones each in their colour. */
    public static List<Stretch> cut(final List<double[]> standing, final Tracing.Layout layout, final BitSet cut, final int path, final int cutColour, final int guide) {
        final List<double[]> dark = new ArrayList<>();
        for (final int[] r : Tracing.stretches(layout, cut, path, Integer.MAX_VALUE)) {
            dark.add(new double[] {r[0] * layout.spacing(), Math.min(layout.lengths()[path], r[1] * layout.spacing())});
        }
        final List<Stretch> out = new ArrayList<>();
        for (final double[] s : standing) {
            double at = s[0];
            for (final double[] d : dark) {
                if (d[1] <= at || d[0] >= s[1]) continue;
                add(out, at, d[0], guide);
                add(out, Math.max(at, d[0]), Math.min(s[1], d[1]), cutColour);
                at = Math.max(at, Math.min(s[1], d[1]));
            }
            add(out, at, s[1], guide);
        }
        return out;
    }

    private static void add(final List<Stretch> out, final double from, final double to, final int argb) {
        if (to > from + 1e-6) out.add(new Stretch(from, to, argb));
    }

    /** Halfway to white, as see-through as it was. */
    static int lighter(final int argb) {
        int out = argb & 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            final int c = argb >> shift & 0xFF;
            out |= c + (255 - c) / 2 << shift;
        }
        return out;
    }
}
