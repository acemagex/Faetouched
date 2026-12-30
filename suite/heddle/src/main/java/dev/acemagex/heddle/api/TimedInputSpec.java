package dev.acemagex.heddle.api;

import java.util.Objects;
import java.util.OptionalInt;
import net.minecraft.nbt.CompoundTag;

/**
 * How a timed input is begun ({@link TimedInputs#start}). Immutable: each method returns a new spec.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/timed-input.md).
 */
public final class TimedInputSpec {

    private final Beat beat;
    private final OptionalInt beats;
    private final boolean suppressMining;
    private final CompoundTag data;

    private TimedInputSpec(final Beat beat, final OptionalInt beats, final boolean suppressMining, final CompoundTag data) {
        this.beat = beat;
        this.beats = beats;
        this.suppressMining = suppressMining;
        this.data = data;
    }

    /** A timed input on this beat, running until stopped, not suppressing mining, with no data. */
    public static TimedInputSpec of(final Beat beat) {
        return new TimedInputSpec(Objects.requireNonNull(beat, "beat"), OptionalInt.empty(), false, new CompoundTag());
    }

    /** Ends by itself after this many beats (a stint's step). */
    public TimedInputSpec beats(final int count) {
        if (count < 1) throw new IllegalArgumentException("a timed input counts at least 1 beat, not " + count);
        return new TimedInputSpec(beat, OptionalInt.of(count), suppressMining, data);
    }

    /** Ordinary mining is stopped on the blocks the owner says it applies to, while it is engaged. */
    public TimedInputSpec suppressMining() {
        return new TimedInputSpec(beat, beats, true, data);
    }

    /** The owner's own small settings, sent to its client handler (colours, a sound's ID). Copied. */
    public TimedInputSpec data(final CompoundTag tag) {
        return new TimedInputSpec(beat, beats, suppressMining, Objects.requireNonNull(tag, "tag").copy());
    }

    public Beat beat() {
        return beat;
    }

    /** The beats it counts, when it ends by itself. */
    public OptionalInt beats() {
        return beats;
    }

    public boolean suppressesMining() {
        return suppressMining;
    }

    /** A copy of the owner's data. */
    public CompoundTag data() {
        return data.copy();
    }

    @Override
    public String toString() {
        return "TimedInputSpec[" + beat + (beats.isPresent() ? ", " + beats.getAsInt() + " beats" : "") + (suppressMining ? ", suppresses mining" : "") + "]";
    }
}
