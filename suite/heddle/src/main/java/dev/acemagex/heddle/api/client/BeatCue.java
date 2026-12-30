package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.Beat;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/**
 * A ready-made cue colour that keeps time with a beat: between two windows it fades in from transparent to
 * {@link BeatCueColours#fadeTo()} (its full alpha reached just as the next window opens); inside a window it is
 * {@link BeatCueColours#window()}; after {@link #miss()} it shows {@link BeatCueColours#miss()} for
 * {@link BeatCueColours#missTicks()} ticks. Shared by Knack's timed strike and Stint's vein beat, each with its own
 * colours. It names no client class, so it can be tested without a game.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/client-cues-and-hud.md), with a constructor over a running timed input (suite/heddle/docs/timed-input.md).
 */
public final class BeatCue implements CueColour {

    private final DoubleUnaryOperator phase;
    private final Beat beat;
    private final BeatCueColours colours;
    private volatile double lastPhase = Double.NaN;
    private volatile double missUntil = Double.NEGATIVE_INFINITY;

    /**
     * A beat cue over any clock.
     *
     * @param phase gives the beat count at a frame (the beat number plus the fraction towards the next) from the
     *        frame's partial tick
     */
    public BeatCue(final DoubleUnaryOperator phase, final Beat beat, final BeatCueColours colours) {
        this.phase = Objects.requireNonNull(phase, "phase");
        this.beat = Objects.requireNonNull(beat, "beat");
        this.colours = Objects.requireNonNull(colours, "colours");
    }

    /** A beat cue keeping time with a running timed input (its beat and its client clock). */
    public BeatCue(final ClientTimedInput input, final BeatCueColours colours) {
        this(pt -> Objects.requireNonNull(input, "input").phase((float) pt), input.beat(), colours);
    }

    /** Shows the miss colour from now (the last frame drawn) for the colours' {@code missTicks}. */
    public void miss() {
        final double now = lastPhase;
        if (!Double.isNaN(now)) missUntil = now + colours.missTicks() / beat.periodTicks();
    }

    @Override
    public int argb(final float partialTick) {
        final double p = phase.applyAsDouble(partialTick);
        lastPhase = p;
        return colourAt(p);
    }

    /** The colour at a beat count, without remembering it (for tests and previews). */
    public int colourAt(final double p) {
        if (p < missUntil) return colours.miss();
        if (beat.inWindow(p)) return colours.window();
        final double period = beat.periodTicks();
        final double window = beat.windowTicks();
        final double sinceBeat = (p - Math.floor(p)) * period;            // ticks since the last beat, past its window here
        final double t = Math.min(1, Math.max(0, (sinceBeat - window) / (period - 2 * window)));
        final int fullAlpha = colours.fadeTo() >>> 24;
        final int alpha = (int) Math.round(fullAlpha * t);
        return (alpha << 24) | (colours.fadeTo() & 0x00FFFFFF);
    }
}
