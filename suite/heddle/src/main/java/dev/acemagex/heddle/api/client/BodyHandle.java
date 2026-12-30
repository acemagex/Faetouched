package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.CellChanges;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.CellSnapshot;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Optional;

/**
 * A shown body of cells on this client (suite/heddle/docs/scenes-cell-bodies.md): its grid as the server last confirmed it, the
 * server's changes applied to it, this client's own predicted chips, and where the crosshair aims on it. Lasts while its
 * scene is shown and the body is in it; then {@link #shown()} is false and every call does nothing.
 *
 * <p><b>Putting the scene again</b> keeps this client's grid and predictions only when the put's {@link CellSnapshot}
 * has the same identity and version as {@link #confirmed()}; otherwise the put's snapshot replaces them. Implemented by
 * Heddle only. Client thread only.
 *
 * <p>Since 0.13.0.
 */
public interface BodyHandle {

    /** How long a predicted chip stays gone without the server confirming it, in milliseconds: then it is drawn again. */
    long PREDICT_MILLIS = 1_000;

    /** The server's grid as last confirmed: identity, version and cells. */
    CellSnapshot confirmed();

    /** What the player sees: the confirmed cells less this client's predictions. */
    CellMask drawn();

    /**
     * Applies the server's change: false, with nothing changed, when it names another grid or another version than
     * {@link #confirmed()}'s (the mod then asks its server for the whole grid again). Each cell the change removes ends its
     * prediction; a change that adds a cell back drops every prediction.
     */
    boolean apply(CellChanges changes);

    /** Cells this client expects the server to remove (its own chips): drawn and picked as gone at once, for at most {@link #PREDICT_MILLIS}. */
    void predict(IntList cells);

    /**
     * Where the crosshair is on this body now, in the grid's own terms, when the body is pickable and aimed at: hovered, or
     * (since 0.18.2) the nearest under the crosshair that takes some button, behind a nearer volume that does not. So two
     * bodies can answer at once.
     */
    Optional<CellAim> aimed();

    /** What a chip would take, outlined on this body through wood and blocks until changed; empty clears it. Kept across a put of the same key. */
    void outline(Optional<ChipOutline> outline);

    boolean shown();
}
