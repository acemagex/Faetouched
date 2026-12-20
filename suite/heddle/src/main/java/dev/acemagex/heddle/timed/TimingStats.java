package dev.acemagex.heddle.timed;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The running figures of B-138's timing readout: per moment (the beat, the middle of the yellow frame as drawn, the sound,
 * the click sent, the server's receipt, the break seen), how far presses were from it in milliseconds (negative: the
 * press came before it). A count, a mean and a spread (the sample standard deviation), kept with Welford's method so
 * a long session neither loses precision nor keeps every value. Plain logic, tested without a game. Internal.
 */
public final class TimingStats {

    /** One moment's figures. */
    public static final class Moment {
        private long count;
        private double mean;
        private double m2;

        public void add(final double ms) {
            if (!Double.isFinite(ms)) return;
            count++;
            final double d = ms - mean;
            mean += d / count;
            m2 += d * (ms - mean);
        }

        public long count() {
            return count;
        }

        public double mean() {
            return count == 0 ? Double.NaN : mean;
        }

        /** The sample standard deviation; 0 with fewer than two values. */
        public double spread() {
            return count < 2 ? 0 : Math.sqrt(m2 / (count - 1));
        }
    }

    private final Map<String, Moment> moments = new LinkedHashMap<>();

    /** Adds a press's offset from a moment (ignored when not finite: a moment that was not seen). */
    public void add(final String moment, final double ms) {
        moments.computeIfAbsent(moment, m -> new Moment()).add(ms);
    }

    public Moment moment(final String moment) {
        return moments.computeIfAbsent(moment, m -> new Moment());
    }

    public void reset() {
        moments.clear();
    }

    /** "beat +12+-8 (20)  sound -14+-9 (20) ...": each moment's mean and spread in ms, with its count. */
    public String summary() {
        final StringBuilder b = new StringBuilder();
        for (final Map.Entry<String, Moment> e : moments.entrySet()) {
            if (e.getValue().count() == 0) continue;
            if (b.length() > 0) b.append("  ");
            b.append(e.getKey()).append(' ').append(signed(e.getValue().mean())).append("+-")
                    .append(String.format(Locale.ROOT, "%.0f", e.getValue().spread())).append(" (").append(e.getValue().count()).append(')');
        }
        return b.length() == 0 ? "no presses yet" : b.toString();
    }

    /** A number of milliseconds with its sign, whole: "+12", "-3", "0", or "-" when not known. */
    public static String signed(final double ms) {
        if (!Double.isFinite(ms)) return "-";
        final long r = Math.round(ms);
        return r > 0 ? "+" + r : Long.toString(r);
    }

    /** Milliseconds between two System.nanoTime readings (a - b), NaN when either is unknown (Long.MIN_VALUE). */
    public static double ms(final long a, final long b) {
        return a == Long.MIN_VALUE || b == Long.MIN_VALUE ? Double.NaN : (a - b) / 1_000_000.0;
    }
}
