package dev.acemagex.heddle.timed;

import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.BeatResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * One run of a timed input as the server keeps it (suite/heddle/docs/timed-input.md), with no game in it: which beat is
 * due on the player's clock, the bound on hits (a bucket over real time), and every beat's result (a hit the server
 * accepted, a mistimed press the client reported, or not played once its window and a grace have passed). Server
 * thread. Internal.
 */
public final class BeatLedger {

    /** Why a hit was refused, or null when it was accepted. */
    public static final String RUNS_AHEAD = "beyond the next beat";

    private final Beat beat;
    private final long firstBeat;
    private final long startedAt;
    /** The run's start on the server's real time (System.nanoTime), or Long.MIN_VALUE when not known (0.9.0, H9). */
    private final long startNanos;
    private final OptionalInt count;
    private final int burst;
    private final double slack;
    private final int graceTicks;
    private long lastAccepted = Long.MIN_VALUE;
    private long resolvedUpTo;
    private final Map<Long, Double> hits = new HashMap<>();
    private final Map<Long, Double> mistimed = new HashMap<>();
    private double tokens;
    private long lastRefillNanos;
    private boolean refilledOnce;

    /**
     * @param firstBeat the number of this run's first beat (a restart continues the numbers)
     * @param startedAt the player's clock when the run began; beat {@code firstBeat} falls one period later
     * @param count the beats this run still counts, if it ends by itself
     * @param burst how many hits may bunch up (a stall's backlog)
     * @param slack how much faster than the beat hits may come back to back, 0 to 1 (1: no bound)
     * @param graceTicks how long after a beat's window its result waits for a late report
     */
    public BeatLedger(final Beat beat, final long firstBeat, final long startedAt, final OptionalInt count, final int burst, final double slack, final int graceTicks) {
        this(beat, firstBeat, startedAt, Long.MIN_VALUE, count, burst, slack, graceTicks);
    }

    /**
     * As above, with the run's start on the server's real time (0.9.0, H9): "the next beat" a hit may reach is then
     * counted on the player's clock or on real time from this start, whichever is further, so a server running slower than
     * 20 ticks a second no longer refuses an honest player's hits (the lag row, H21: at 18 ticks a second a perfect run
     * kept 12 of 18 and 12 of 60 hits before). Real time is the server's own, so a client cannot hurry it; the bucket
     * still bounds how fast hits come.
     *
     * @param startNanos the run's start, {@code System.nanoTime()} on the server
     */
    public BeatLedger(final Beat beat, final long firstBeat, final long startedAt, final long startNanos, final OptionalInt count, final int burst, final double slack,
            final int graceTicks) {
        this.beat = beat;
        this.firstBeat = firstBeat;
        this.startedAt = startedAt;
        this.startNanos = startNanos;
        this.count = count;
        this.burst = Math.max(1, burst);
        this.slack = Math.max(0, Math.min(1, slack));
        this.graceTicks = Math.max(0, graceTicks);
        this.resolvedUpTo = firstBeat - 1;
        this.tokens = this.burst;
    }

    public long firstBeat() {
        return firstBeat;
    }

    public long startedAt() {
        return startedAt;
    }

    /**
     * The beat most recently due at this clock. A run's first beat falls one period after its start (so a counted run of
     * n beats has n beats to play, and ends at start + n periods + window + grace, suite/heddle/docs/timed-input.md); until
     * then this answers firstBeat - 1.
     */
    public long currentBeat(final long now) {
        if (now < startedAt) return firstBeat - 1;
        return firstBeat - 1 + (long) Math.floor((now - startedAt) / beat.periodTicks());
    }

    /**
     * The beat most recently due by the server's real time since the run began (0.9.0, H9), as the client's own beat clock
     * counts it; firstBeat - 1 before the first, or when the run's real start is not known.
     */
    public long currentBeatReal(final long nanos) {
        if (startNanos == Long.MIN_VALUE || nanos < startNanos) return firstBeat - 1;
        return firstBeat - 1 + (long) Math.floor((nanos - startNanos) / (beat.periodTicks() * 50_000_000.0));
    }

    /**
     * How far, in ticks, a moment on the server's real time is from beat b by the server's own reckoning (B-138's
     * timing readout: where the server stands when a hit arrives; negative: before the beat). NaN when the run's real
     * start is not known.
     */
    public double realOffsetTicks(final long b, final long nanos) {
        if (startNanos == Long.MIN_VALUE) return Double.NaN;
        return (nanos - startNanos) / 50_000_000.0 - (b - firstBeat + 1) * beat.periodTicks();
    }

    /** The last beat this run counts, or Long.MAX_VALUE when it runs until stopped. */
    public long lastBeat() {
        return count.isPresent() ? firstBeat + count.getAsInt() - 1 : Long.MAX_VALUE;
    }

    /** When beat b falls, on the player's clock: the first one period after the start. */
    double timeOf(final long b) {
        return startedAt + (b - firstBeat + 1) * beat.periodTicks();
    }

    /**
     * A hit the client reports: accepted (and recorded) when its beat is in this run, above the last accepted one, not
     * already resolved, at most one beat ahead of the server's own count, and the bucket has a hit. Answers why not, or
     * null when accepted.
     */
    public String hit(final long b, final double offsetTicks, final long now, final long nanos) {
        if (!Double.isFinite(offsetTicks) || Math.abs(offsetTicks) > beat.windowTicks()) return "not inside the window";
        if (b < firstBeat || b > lastBeat()) return "not a beat of this run";
        if (b <= lastAccepted) return "not above the last accepted beat";
        if (b <= resolvedUpTo) return "already resolved";
        if (b > Math.max(currentBeat(now), currentBeatReal(nanos)) + 1) return RUNS_AHEAD;
        refill(nanos);
        if (tokens < 1) return "too fast for the beat";
        tokens -= 1;
        lastAccepted = b;
        hits.put(b, offsetTicks);
        mistimed.remove(b);
        return null;
    }

    /**
     * A mistimed press the client reports: recorded unless the beat was hit, resolved, is not of this run, or is more than
     * one ahead of the server's own count, as for a hit (or a client could fill the ledger with beats that never fall).
     */
    public void mistimed(final long b, final double offsetTicks, final long now, final long nanos) {
        if (!Double.isFinite(offsetTicks) || b < firstBeat || b > lastBeat() || b <= resolvedUpTo || hits.containsKey(b)) return;
        if (b > Math.max(currentBeat(now), currentBeatReal(nanos)) + 1) return;
        mistimed.putIfAbsent(b, offsetTicks);
    }

    private void refill(final long nanos) {
        if (!refilledOnce) {
            refilledOnce = true;
            lastRefillNanos = nanos;
            return;
        }
        if (slack >= 1) {
            tokens = burst;
            lastRefillNanos = nanos;
            return;
        }
        final double interval = beat.periodTicks() * 50_000_000.0 * (1 - slack);
        final double gained = (nanos - lastRefillNanos) / interval;
        if (gained > 0) {
            tokens = Math.min(burst, tokens + gained);
            lastRefillNanos = nanos;
        }
    }

    /** The results of every beat whose window and grace have passed by this clock, in beat order. */
    public List<BeatResult> resolve(final long now) {
        final List<BeatResult> out = new ArrayList<>();
        final long upTo = Math.min(lastBeat(), currentBeat(now));
        for (long b = resolvedUpTo + 1; b <= upTo; b++) {
            if (timeOf(b) + beat.windowTicks() + graceTicks > now) break;
            out.add(result(b));
            resolvedUpTo = b;
        }
        return out;
    }

    /** The last beat that has fallen by now, or that a hit just before it was taken for: such a beat is played, not still to come. */
    private long lastPlayed(final long now) {
        return Math.max(currentBeat(now), lastAccepted);
    }

    /** At an end: the results of every beat that has fallen, or was hit just before, and is not yet resolved (NOT_PLAYED unless played). */
    public List<BeatResult> drain(final long now) {
        final List<BeatResult> out = new ArrayList<>();
        final long upTo = Math.min(lastBeat(), lastPlayed(now));
        for (long b = resolvedUpTo + 1; b <= upTo; b++) {
            out.add(result(b));
            resolvedUpTo = b;
        }
        return out;
    }

    private BeatResult result(final long b) {
        final Double hit = hits.remove(b);
        if (hit != null) return new BeatResult(b, BeatResult.Kind.HIT, OptionalDouble.of(hit));
        final Double miss = mistimed.remove(b);
        if (miss != null) return new BeatResult(b, BeatResult.Kind.MISTIMED, OptionalDouble.of(miss));
        return new BeatResult(b, BeatResult.Kind.NOT_PLAYED, OptionalDouble.empty());
    }

    /** Whether a counted run has run out by this clock: its last beat's window and grace are past. */
    public boolean countedOut(final long now) {
        return count.isPresent() && timeOf(lastBeat()) + beat.windowTicks() + graceTicks <= now;
    }

    /** For a restart: the beats a counted run still has after the ones that have fallen by now; empty if uncounted. */
    public OptionalInt beatsLeft(final long now) {
        if (count.isEmpty()) return OptionalInt.empty();
        return OptionalInt.of((int) Math.max(0, lastBeat() - lastPlayed(now)));
    }

    /** For a restart: the number the next run's first beat takes, continuing this run's count. */
    public long nextFirstBeat(final long now) {
        return Math.max(lastPlayed(now), resolvedUpTo) + 1;
    }
}
