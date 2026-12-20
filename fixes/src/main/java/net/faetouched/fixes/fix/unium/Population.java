package net.faetouched.fixes.fix.unium;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * A set of trees as the parity test counts them (B-230, second round): each tree a key (its species, or the leaves the
 * eye sees) and a height. Gives each key's share, the gap between two sets' shares, and the spread of heights. Plain
 * Java, unit-tested on its own.
 */
public final class Population {

    /** The quantiles reported for heights: 10th, 25th, 50th, 75th and 90th percentile. */
    static final double[] QUANTILES = {0.10, 0.25, 0.50, 0.75, 0.90};

    private final List<String> keys = new ArrayList<>();
    private final List<Integer> heights = new ArrayList<>();

    public void add(String key, int height) {
        keys.add(key);
        heights.add(height);
    }

    public int size() {
        return keys.size();
    }

    /** Each key's share of the trees, in key order. */
    public Map<String, Double> shares() {
        final Map<String, Double> out = new TreeMap<>();
        for (String k : keys) {
            out.merge(k, 1.0, Double::sum);
        }
        out.replaceAll((k, v) -> v / keys.size());
        return out;
    }

    /**
     * The total variation distance between two sets' shares: half the sum of the differences, 0 for the same mix, 1 for
     * no key in common. {@code NaN} when either set is empty.
     */
    public static double gap(Population a, Population b) {
        if (a.size() == 0 || b.size() == 0) {
            return Double.NaN;
        }
        final Map<String, Double> sa = a.shares();
        final Map<String, Double> sb = b.shares();
        final Set<String> all = new HashSet<>(sa.keySet());
        all.addAll(sb.keySet());
        double sum = 0;
        for (String k : all) {
            sum += Math.abs(sa.getOrDefault(k, 0.0) - sb.getOrDefault(k, 0.0));
        }
        return sum / 2;
    }

    /** The heights at {@link #QUANTILES} (nearest rank), or {@code null} for an empty set. */
    public double[] quantiles() {
        if (heights.isEmpty()) {
            return null;
        }
        final List<Integer> h = new ArrayList<>(heights);
        Collections.sort(h);
        final double[] q = new double[QUANTILES.length];
        for (int i = 0; i < q.length; i++) {
            final int rank = (int) Math.ceil(QUANTILES[i] * h.size());
            q[i] = h.get(Math.max(0, Math.min(h.size() - 1, rank - 1)));
        }
        return q;
    }

    public double meanHeight() {
        if (heights.isEmpty()) {
            return Double.NaN;
        }
        double s = 0;
        for (int v : heights) {
            s += v;
        }
        return s / heights.size();
    }

    /** The mean difference between two sets' height quantiles (b minus a), signed: positive when b is taller. */
    public static double quantileShift(Population a, Population b) {
        final double[] qa = a.quantiles();
        final double[] qb = b.quantiles();
        if (qa == null || qb == null) {
            return Double.NaN;
        }
        double s = 0;
        for (int i = 0; i < qa.length; i++) {
            s += qb[i] - qa[i];
        }
        return s / qa.length;
    }

    /** The mean absolute difference between two sets' height quantiles. */
    public static double quantileGap(Population a, Population b) {
        final double[] qa = a.quantiles();
        final double[] qb = b.quantiles();
        if (qa == null || qb == null) {
            return Double.NaN;
        }
        double s = 0;
        for (int i = 0; i < qa.length; i++) {
            s += Math.abs(qb[i] - qa[i]);
        }
        return s / qa.length;
    }

    /** This set's mean height for one key, or {@code NaN}. */
    public double meanHeight(String key) {
        double s = 0;
        int n = 0;
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).equals(key)) {
                s += heights.get(i);
                n++;
            }
        }
        return n == 0 ? Double.NaN : s / n;
    }

    /** {"n":..,"mean":..,"q":[..],"shares":{..}} */
    public String json() {
        final StringBuilder b = new StringBuilder("{\"n\":").append(size()).append(",\"mean\":").append(num(meanHeight()))
                .append(",\"q\":");
        final double[] q = quantiles();
        if (q == null) {
            b.append("null");
        } else {
            b.append('[');
            for (int i = 0; i < q.length; i++) {
                b.append(i == 0 ? "" : ",").append(num(q[i]));
            }
            b.append(']');
        }
        b.append(",\"shares\":{");
        boolean first = true;
        for (Map.Entry<String, Double> e : shares().entrySet()) {
            b.append(first ? "" : ",").append('"').append(e.getKey()).append("\":").append(num(e.getValue()));
            first = false;
        }
        return b.append("}}").toString();
    }

    /** Per key of {@code a}: {"key":[nA, nB, meanA, meanB], ...}, for the keys either set holds at least {@code min} of. */
    public static String perKey(Population a, Population b, int min) {
        final Map<String, int[]> counts = new TreeMap<>();
        for (String k : a.keys) {
            counts.computeIfAbsent(k, x -> new int[2])[0]++;
        }
        for (String k : b.keys) {
            counts.computeIfAbsent(k, x -> new int[2])[1]++;
        }
        final StringBuilder s = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, int[]> e : counts.entrySet()) {
            if (Math.max(e.getValue()[0], e.getValue()[1]) < min) {
                continue;
            }
            s.append(first ? "" : ",").append('"').append(e.getKey()).append("\":[").append(e.getValue()[0]).append(',')
                    .append(e.getValue()[1]).append(',').append(num(a.meanHeight(e.getKey()))).append(',')
                    .append(num(b.meanHeight(e.getKey()))).append(']');
            first = false;
        }
        return s.append('}').toString();
    }

    static String num(double v) {
        return Double.isNaN(v) ? "null" : String.format(Locale.ROOT, "%.3f", v);
    }
}
