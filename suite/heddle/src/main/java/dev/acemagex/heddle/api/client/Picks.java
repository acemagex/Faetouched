package dev.acemagex.heddle.api.client;

import java.util.Optional;

/**
 * The crosshair's pick on this client (H5). Implemented by Heddle only. Client thread only.
 *
 * <p>Since 0.10.0.
 */
public interface Picks {
    /** The pick volume the crosshair holds now, if any (its last {@code ENTER} or {@code MOVE}). */
    Optional<ClientHover> hovered();

    /**
     * Adds a chip to the held stroke (since 0.13.0, suite/heddle/docs/scenes-picking-and-effects.md): true when taken; false when no held
     * stroke on a grid of cells (a body, or a cells pick volume) is open, or the nearest volume under the crosshair that
     * takes the stroke's button is another than the stroke's (since 0.18.2; before, the nearest volume whatever it took,
     * the one {@link #hovered()} still names). Every waiting chip leaves at the next frame, in samples of at most {@code PickSample.MAX_CHIPS} (several
     * in that frame when more wait), each reporting the hit the first waiting chip was decided on; chips still waiting when
     * the stroke ends go in a last sample before its release. Call it before predicting the chip's cells. Client thread.
     */
    boolean chip(dev.acemagex.heddle.api.CellChip chip);
}
