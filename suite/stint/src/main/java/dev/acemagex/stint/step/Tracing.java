package dev.acemagex.stint.step;

import dev.acemagex.stint.api.Traced;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Tracing's rules, pure (docs/carving-and-tracing.md): paths cut into stations, a sample judged on or off the paths
 * within a tolerance, coverage from consecutive on-samples of one stroke, and the score. Shared by the server's step
 * and the plain tests; the client draws from what the server sends.
 */
public final class Tracing {

    /** Stations in all paths at most; a longer total gets wider stations. */
    public static final int MAX_STATIONS = 2_048;
    /** How many tolerances, beyond the straight distance between two samples, a join may skip along the path. */
    public static final double JOIN_SLACK = 4;

    private Tracing() {
    }

    /** The paths, cut into stations: each path's length, its first station's index and its station count, and the spacing. */
    public record Layout(List<List<Vec3>> paths, double[] lengths, int[] first, int[] count, double spacing, int total) {

        /** The station a distance along a path falls in. */
        public int station(final int path, final double along) {
            final int k = (int) Math.floor(along / spacing);
            return first[path] + Math.max(0, Math.min(count[path] - 1, k));
        }
    }

    /** Lays stations every tolerance along the paths (or wider, so there are at most {@link #MAX_STATIONS}). */
    public static Layout layout(final List<List<Vec3>> paths, final double tolerance) {
        final double[] lengths = new double[paths.size()];
        double sum = 0;
        for (int p = 0; p < paths.size(); p++) {
            final List<Vec3> pts = paths.get(p);
            double l = 0;
            for (int i = 1; i < pts.size(); i++) l += pts.get(i).distanceTo(pts.get(i - 1));
            lengths[p] = l;
            sum += l;
        }
        double spacing = Math.max(tolerance, 1e-6);
        // each path keeps at least one station; the rest are bounded by the total
        if (Math.ceil(sum / spacing) + paths.size() > MAX_STATIONS) spacing = sum / Math.max(1, MAX_STATIONS - paths.size());
        final int[] first = new int[paths.size()];
        final int[] count = new int[paths.size()];
        int total = 0;
        for (int p = 0; p < paths.size(); p++) {
            first[p] = total;
            count[p] = Math.max(1, (int) Math.ceil(lengths[p] / spacing));
            total += count[p];
        }
        return new Layout(List.copyOf(paths), lengths, first, count, spacing, total);
    }

    /** The nearest point on the paths to a sample: its path, its distance along that path, and how far the sample is from it. */
    public record Nearest(int path, double along, double distance) { }

    public static Nearest nearest(final Layout layout, final Vec3 sample) {
        return nearest(layout, sample, -1);
    }

    /** The nearest point on the paths, or on the one path named ({@code only} at 0 or more). */
    private static Nearest nearest(final Layout layout, final Vec3 sample, final int only) {
        int bestPath = -1;
        double bestAlong = 0;
        double best = Double.MAX_VALUE;
        for (int p = only < 0 ? 0 : only; p < (only < 0 ? layout.paths().size() : only + 1); p++) {
            final List<Vec3> pts = layout.paths().get(p);
            double before = 0;
            for (int i = 1; i < pts.size(); i++) {
                final Vec3 a = pts.get(i - 1);
                final Vec3 b = pts.get(i);
                final Vec3 ab = b.subtract(a);
                final double len2 = ab.lengthSqr();
                double t = len2 < 1e-12 ? 0 : sample.subtract(a).dot(ab) / len2;
                t = Math.max(0, Math.min(1, t));
                final Vec3 on = a.add(ab.scale(t));
                final double d = on.distanceTo(sample);
                if (d < best) {
                    best = d;
                    bestPath = p;
                    bestAlong = before + Math.sqrt(len2) * t;
                }
                before += Math.sqrt(len2);
            }
        }
        return new Nearest(bestPath, bestAlong, best);
    }

    /**
     * The station of every pass of the paths through a place (0.11.0): a path may run through it more than once, out and
     * back; a place on the border of two stations is in both.
     */
    static BitSet through(final Layout layout, final Vec3 place) {
        final BitSet out = new BitSet();
        for (int p = 0; p < layout.paths().size(); p++) {
            final List<Vec3> pts = layout.paths().get(p);
            double before = 0;
            for (int i = 1; i < pts.size(); i++) {
                final Vec3 a = pts.get(i - 1);
                final Vec3 ab = pts.get(i).subtract(a);
                final double len2 = ab.lengthSqr();
                final double t = len2 < 1e-12 ? 0 : Math.max(0, Math.min(1, place.subtract(a).dot(ab) / len2));
                if (a.add(ab.scale(t)).distanceTo(place) <= 1e-6) {
                    final double along = before + Math.sqrt(len2) * t;
                    out.set(layout.station(p, along - 1e-6));
                    out.set(layout.station(p, along + 1e-6));
                }
                before += Math.sqrt(len2);
            }
        }
        return out;
    }

    /** The point a distance along a path (0.11.0), clamped to its ends. */
    public static Vec3 at(final Layout layout, final int path, final double along) {
        final List<Vec3> pts = layout.paths().get(path);
        double before = 0;
        for (int i = 1; i < pts.size(); i++) {
            final double len = pts.get(i).distanceTo(pts.get(i - 1));
            if (along <= before + len || i == pts.size() - 1) {
                return pts.get(i - 1).lerp(pts.get(i), len < 1e-12 ? 0 : Math.max(0, Math.min(1, (along - before) / len)));
            }
            before += len;
        }
        return pts.get(0);
    }

    /** What a step keeps of one stroke between samples: its last on-sample, or none. */
    public record Last(int path, double along, Vec3 at) { }

    /**
     * Judges one sample of a stroke: whether it is on (within the tolerance of a path), and the stations it covers, set
     * in {@code covered}. Two consecutive on-samples of the stroke on the same path cover the stations between their
     * projections when those are at most the straight distance between the samples plus {@link #JOIN_SLACK} tolerances
     * apart along the path (a jump across a gap covers nothing but the new sample's own station). Returns the stroke's
     * new last on-sample (none when off: an off sample breaks the run).
     */
    public static Judged judge(final Layout layout, final double tolerance, final Last last, final Vec3 sample, final BitSet covered) {
        Nearest n = nearest(layout, sample);
        // 0.8.0: where two paths meet or run together the stroke stays on its own, so its run is not broken there
        if (last != null && n.path() >= 0 && n.path() != last.path()) {
            final Nearest own = nearest(layout, sample, last.path());
            if (own.distance() <= n.distance() + 1e-6) n = own;
        }
        // an off sample breaks the stroke's run: the next on sample joins nothing before it (the analyst's check, 9)
        if (n.path() < 0 || n.distance() > tolerance) return new Judged(false, null);
        final BitSet touched = new BitSet();
        touched.set(layout.station(n.path(), n.along()));
        if (last != null && last.path() == n.path()) {
            final double gap = Math.abs(n.along() - last.along());
            if (gap <= last.at().distanceTo(sample) + JOIN_SLACK * tolerance) {
                final int a = layout.station(n.path(), Math.min(n.along(), last.along()));
                final int b = layout.station(n.path(), Math.max(n.along(), last.along()));
                touched.set(a, b + 1);
            }
        }
        covered.or(touched);
        twins(layout, touched, covered);
        return new Judged(true, new Last(n.path(), n.along(), sample));
    }

    /**
     * 0.8.0: a stretch two paths share (two legs of a web over the same faces, one line to the eye) is covered on both:
     * each station the sample touched also covers every station whose middle lies within half a station of its own.
     * Without this the nearest path would take every sample and the other's stretch could never be covered. Touched, not
     * newly covered: a leg may share its line with one that is finished already.
     */
    private static void twins(final Layout layout, final BitSet touched, final BitSet covered) {
        final Vec3[] middles = middles(layout);
        final double within = layout.spacing() / 2 + 1e-6;
        for (int i = touched.nextSetBit(0); i >= 0; i = touched.nextSetBit(i + 1)) {
            for (int j = 0; j < middles.length; j++) {
                if (!covered.get(j) && middles[j].distanceTo(middles[i]) <= within) covered.set(j);
            }
        }
    }

    /** Where each station's middle lies. */
    static Vec3[] middles(final Layout layout) {
        final Vec3[] out = new Vec3[layout.total()];
        for (int p = 0; p < layout.paths().size(); p++) {
            final List<Vec3> pts = layout.paths().get(p);
            int seg = 1;
            double before = 0;
            for (int k = 0; k < layout.count()[p]; k++) {
                final double at = Math.min(layout.lengths()[p], (k + 0.5) * layout.spacing());
                double len = pts.get(seg).distanceTo(pts.get(seg - 1));
                while (seg < pts.size() - 1 && before + len < at) {
                    before += len;
                    seg++;
                    len = pts.get(seg).distanceTo(pts.get(seg - 1));
                }
                final double t = len < 1e-12 ? 0 : Math.max(0, Math.min(1, (at - before) / len));
                out[layout.first()[p] + k] = pts.get(seg - 1).lerp(pts.get(seg), t);
            }
        }
        return out;
    }

    public record Judged(boolean on, Last last) { }

    /**
     * The covered stretches of a path as station runs, {@code { from, to }} from its first station ({@code to} not
     * covered); past {@code most}, those with the smallest gaps between them joined until they fit (0.11.0).
     */
    public static List<int[]> stretches(final Layout layout, final BitSet covered, final int path, final int most) {
        final int first = layout.first()[path];
        final int end = first + layout.count()[path];
        final List<int[]> out = new ArrayList<>();
        for (int i = covered.nextSetBit(first); i >= 0 && i < end; ) {
            final int j = Math.min(end, covered.nextClearBit(i));
            out.add(new int[] {i - first, j - first});
            i = covered.nextSetBit(j);
        }
        while (out.size() > most) {
            int least = 1;
            for (int k = 2; k < out.size(); k++) if (out.get(k)[0] - out.get(k - 1)[1] < out.get(least)[0] - out.get(least - 1)[1]) least = k;
            out.get(least - 1)[1] = out.get(least)[1];
            out.remove(least);
        }
        return out;
    }

    /** 0.30.0: the covered stations as stretches of their paths, in blocks. */
    static List<Traced.Stretch> told(final Layout layout, final BitSet covered) {
        final List<Traced.Stretch> out = new ArrayList<>();
        for (int p = 0; p < layout.paths().size(); p++) {
            final double end = layout.lengths()[p];
            for (final int[] run : stretches(layout, covered, p, Integer.MAX_VALUE)) {
                out.add(new Traced.Stretch(p, Math.min(end, run[0] * layout.spacing()), Math.min(end, run[1] * layout.spacing())));
            }
        }
        return out;
    }

    /** 0.30.0: the stations whose middle lies in one of these stretches, so that other stations than the ones it was told by do no harm. */
    static BitSet covered(final Layout layout, final List<Traced.Stretch> told) {
        final BitSet out = new BitSet();
        for (final Traced.Stretch s : told) {
            if (s.path() >= layout.paths().size()) continue;
            for (int k = 0; k < layout.count()[s.path()]; k++) {
                final double middle = (k * layout.spacing() + Math.min(layout.lengths()[s.path()], (k + 1) * layout.spacing())) / 2;
                if (middle >= s.from() - 1e-9 && middle <= s.to() + 1e-9) out.set(layout.first()[s.path()] + k);
            }
        }
        return out;
    }

    /** The share of stations covered. */
    public static double coverage(final Layout layout, final BitSet covered) {
        return layout.total() == 0 ? 0 : (double) covered.cardinality() / layout.total();
    }

    /** The score when the trace passes: coverage times accuracy (the on-samples' share; 0 with no samples). */
    public static double score(final double coverage, final int on, final int samples) {
        return samples <= 0 ? 0 : Math.max(0, Math.min(1, coverage * on / samples));
    }

    /** 0.23.0: the most samples one pass along these paths brings, since those closer than half a tolerance are not counted. */
    static int once(final List<List<Vec3>> paths, final double tolerance) {
        double length = 0;
        for (final List<Vec3> path : paths) for (int i = 1; i < path.size(); i++) length += path.get(i).distanceTo(path.get(i - 1));
        return paths.size() + (int) (length / (tolerance / 2) + 1e-6);
    }

    /** 0.23.0: the share of the samples that were on, of which no more than {@code most} count; each one off always does. */
    static double accuracy(final int on, final int samples, final int most) {
        final int kept = Math.min(on, most);
        return samples <= 0 ? 0 : kept / (double) (kept + samples - on);
    }

    // ---- the shown paths: quantised so 256 points fit a step's 4 KiB ---------------------------------------------

    /** Points are sent as shorts in 1/QUANT of a block from the target's origin: within 64 blocks either way. */
    public static final int QUANT = 512;

    /** A path quantised against an origin; a point too far for a short is clamped (the paths are bounded at load). */
    public static short[] quantise(final List<Vec3> path, final Vec3 origin) {
        final short[] out = new short[path.size() * 3];
        for (int i = 0; i < path.size(); i++) {
            final Vec3 p = path.get(i).subtract(origin);
            out[i * 3] = q(p.x);
            out[i * 3 + 1] = q(p.y);
            out[i * 3 + 2] = q(p.z);
        }
        return out;
    }

    public static List<Vec3> unquantise(final short[] q, final Vec3 origin) {
        final List<Vec3> out = new ArrayList<>(q.length / 3);
        for (int i = 0; i + 2 < q.length; i += 3) out.add(origin.add(q[i] / (double) QUANT, q[i + 1] / (double) QUANT, q[i + 2] / (double) QUANT));
        return out;
    }

    private static short q(final double d) {
        return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(d * QUANT)));
    }
}
