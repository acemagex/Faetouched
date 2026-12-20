package dev.acemagex.heddle.api.client;

/**
 * A cue's colour, which may change from frame to frame: ARGB (alpha in the top byte) at a frame. Implemented by mods,
 * or use Heddle's {@link BeatCue}. Called on the render thread once per cue per frame: keep it cheap.
 *
 * <p>Since 0.7.0.
 */
@FunctionalInterface
public interface CueColour {

    /** The colour now. {@code partialTick} is the frame's fraction of a tick, from 0 to 1. */
    int argb(float partialTick);

    /** A colour that never changes. */
    static CueColour fixed(final int argb) {
        return partialTick -> argb;
    }
}
