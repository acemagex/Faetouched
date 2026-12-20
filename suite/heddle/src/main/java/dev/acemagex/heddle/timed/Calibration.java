package dev.acemagex.heddle.timed;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One round of B-138's calibration: the player's taps against a beat, in milliseconds after it (negative: before), and
 * the lead they ask for. Taps far from the round's median (more than three robust deviations, at least 40 ms) are
 * dropped as slips; a round with too few taps left, or whose kept taps spread too widely, is refused rather than
 * trusted. The lead is the kept taps' mean, whole milliseconds, within the settings' range: what the player sees or
 * hears is moved that much earlier, so their tap lands on the judged beat. Plain logic, tested without a game. Internal.
 */
public final class Calibration {

    /** The fewest taps a round must keep. */
    public static final int MIN_TAPS = 12;
    /** The widest spread (sample standard deviation, ms) of the kept taps a round may have. */
    public static final double MAX_SPREAD_MS = 60;
    /** A tap this close to the median is never a slip, however tight the round. */
    public static final double MIN_SLIP_MS = 40;
    /** The leads' range, as the client settings allow. */
    public static final int MAX_LEAD_MS = 250;

    /** What a round gives: accepted with its lead, or refused with why. */
    public record Result(boolean accepted, int leadMs, double meanMs, double spreadMs, int kept, int dropped, String why) { }

    private final List<Double> taps = new ArrayList<>();

    public void add(final double offsetMs) {
        if (Double.isFinite(offsetMs)) taps.add(offsetMs);
    }

    public int count() {
        return taps.size();
    }

    public Result result() {
        final int n = taps.size();
        if (n < MIN_TAPS) return new Result(false, 0, Double.NaN, Double.NaN, n, 0, "only " + n + " taps; a round needs at least " + MIN_TAPS);
        final double median = median(taps.stream().mapToDouble(Double::doubleValue).toArray());
        final double mad = median(taps.stream().mapToDouble(t -> Math.abs(t - median)).toArray());
        final double limit = Math.max(MIN_SLIP_MS, 3 * 1.4826 * mad);
        final TimingStats.Moment kept = new TimingStats.Moment();
        int dropped = 0;
        for (final double t : taps) {
            if (Math.abs(t - median) <= limit) kept.add(t);
            else dropped++;
        }
        if (kept.count() < MIN_TAPS) {
            return new Result(false, 0, kept.mean(), kept.spread(), (int) kept.count(), dropped, "only " + kept.count() + " taps kept after dropping " + dropped + " slips");
        }
        if (kept.spread() > MAX_SPREAD_MS) {
            return new Result(false, 0, kept.mean(), kept.spread(), (int) kept.count(), dropped,
                    "too uneven: the taps spread " + Math.round(kept.spread()) + " ms (at most " + Math.round(MAX_SPREAD_MS) + ")");
        }
        final int lead = (int) Math.max(-MAX_LEAD_MS, Math.min(MAX_LEAD_MS, Math.round(kept.mean())));
        return new Result(true, lead, kept.mean(), kept.spread(), (int) kept.count(), dropped, null);
    }

    private static double median(final double[] v) {
        final double[] s = v.clone();
        Arrays.sort(s);
        return s.length % 2 == 1 ? s[s.length / 2] : (s[s.length / 2 - 1] + s[s.length / 2]) / 2;
    }
}
