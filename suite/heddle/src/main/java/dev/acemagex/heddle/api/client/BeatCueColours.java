package dev.acemagex.heddle.api.client;

/**
 * The colours of a {@link BeatCue}, each ARGB: the colour the cue fades in to between two windows ({@code fadeTo}, its
 * alpha reached just as the window opens), the colour inside the window, and the colour a miss flashes for
 * {@code missTicks} ticks. An owner reads them from its own data (the Knack contract: "fades in from transparent to
 * opaque blue, then turns gold during the window"; a miss "flash[es] the block red").
 *
 * <p>Since 0.7.0.
 */
public record BeatCueColours(int fadeTo, int window, int miss, double missTicks) {

    public BeatCueColours {
        if (!Double.isFinite(missTicks) || missTicks < 0) throw new IllegalArgumentException("missTicks must be at least 0, not " + missTicks);
    }
}
