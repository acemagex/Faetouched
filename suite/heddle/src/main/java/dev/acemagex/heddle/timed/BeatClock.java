package dev.acemagex.heddle.timed;

import dev.acemagex.heddle.api.Beat;
import java.util.OptionalLong;
import org.jetbrains.annotations.Nullable;

/**
 * One run of a timed input as the client keeps it (suite/heddle/docs/timed-input.md), with no game in it: its own clock in
 * real time, standing still while the game is paused; the phase; the beats passing; and the judging of a press from the
 * press's own time. Every judged press spends the beat it was aimed at. Client thread. Internal.
 */
public final class BeatClock {

    private static final double NANOS_PER_TICK = 50_000_000.0;

    /** A judged press: the beat aimed at, how far from it in ticks (negative: early), and whether it hit. */
    public record Judgement(long beat, double offsetTicks, boolean hit) { }

    private final Beat beat;
    private final long firstBeat;
    private final OptionalLong lastBeat;
    private long elapsedNanos;
    private long lastNanos;
    private boolean paused;
    private long lastSpent = Long.MIN_VALUE;
    private long lastTold;

    /** @param beatsLeft the beats this run counts, or -1 when it runs until stopped */
    public BeatClock(final Beat beat, final long firstBeat, final int beatsLeft, final long startNanos) {
        this.beat = beat;
        this.firstBeat = firstBeat;
        this.lastBeat = beatsLeft < 0 ? OptionalLong.empty() : OptionalLong.of(firstBeat + beatsLeft - 1);
        this.lastNanos = startNanos;
        this.lastTold = firstBeat - 1;
    }

    /** Moves the clock to now; time while the game was paused does not count. */
    public void advance(final long nanos, final boolean gamePaused) {
        if (nanos > lastNanos) {
            if (!paused) elapsedNanos += nanos - lastNanos;
            lastNanos = nanos;
        }
        paused = gamePaused;
    }

    /**
     * Ticks since the run began, at a moment near the last advance: after it, or (since B-138, for a cue or sound
     * shifted late) a little before it, counted back from it; while the game is paused, the advance's own value.
     */
    public double ticksAt(final long nanos) {
        final long extra = paused ? 0 : nanos - lastNanos;
        return Math.max(0, elapsedNanos + extra) / NANOS_PER_TICK;
    }

    /**
     * The beat number plus the fraction towards the next. The run's first beat falls one period after its start (as on
     * the server, BeatLedger), so the phase starts at firstBeat - 1.
     */
    public double phaseAt(final long nanos) {
        return firstBeat - 1 + ticksAt(nanos) / beat.periodTicks();
    }

    /** The beats that have fallen since last asked, in order (for the beat sound); at most 8 at once. */
    public long[] passed(final long nanos) {
        long now = (long) Math.floor(phaseAt(nanos));
        if (lastBeat.isPresent()) now = Math.min(now, lastBeat.getAsLong());
        if (now <= lastTold) return new long[0];
        final long from = Math.max(lastTold + 1, now - 7);
        final long[] out = new long[(int) (now - from + 1)];
        for (int i = 0; i < out.length; i++) out[i] = from + i;
        lastTold = now;
        return out;
    }

    /**
     * When beat n falls, on the same real-time clock as {@code nanos} (System.nanoTime), seen from a moment at or after
     * the last advance; a beat in the past or the future alike (B-138's timing readout). Time while the game was paused
     * does not count, so a beat across a pause is placed as if the pause had not been.
     */
    public long beatNanos(final long n, final long nanos) {
        final double beatTicks = (n - firstBeat + 1) * beat.periodTicks();
        return nanos - Math.round((ticksAt(nanos) - beatTicks) * NANOS_PER_TICK);
    }

    /**
     * Judges a press made at this moment: the beat aimed at is the nearest; a hit when inside its window and not spent.
     * The beat is spent either way. Null when the press aims before the run's first beat or past a counted run's last
     * (not a strike).
     */
    @Nullable
    public Judgement judge(final long pressNanos) {
        final double t = ticksAt(pressNanos);
        final long n = firstBeat - 1 + Math.round(t / beat.periodTicks());
        if (n < firstBeat || lastBeat.isPresent() && n > lastBeat.getAsLong()) return null;
        final double offset = t - (n - firstBeat + 1) * beat.periodTicks();
        final boolean hit = Math.abs(offset) <= beat.windowTicks() && n > lastSpent;
        if (n > lastSpent) lastSpent = n;
        return new Judgement(n, offset, hit);
    }
}
