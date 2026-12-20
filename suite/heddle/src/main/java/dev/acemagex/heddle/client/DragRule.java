package dev.acemagex.heddle.client;

import java.util.Objects;
import net.minecraft.core.Direction;

/**
 * Heddle's test handler's drag rule (0.13.0, api-sketch-0.13.md, section 10.2; the analyst's check, finding 4), from the
 * author's words: "The removal should be applied not to a newly revealed pixel face that happens on the initial click,
 * but to the next new face they aim at, when they move their mouse", and answer 93 "A": a face the drag uncovered may be
 * chipped once the crosshair has left it and comes back. A pure function on a remembered pair {@code seen}:
 * <ul>
 * <li>on the press: chip the pair under the crosshair; then {@code seen} becomes the pair under the same ray after the
 * chip ({@link #chipped});</li>
 * <li>each later frame with the button down: chip only when the crosshair's pair differs from {@code seen} and the ray
 * moved since the last frame (then {@link #chipped} again); on a frame with no chip, {@code seen} becomes the pair under
 * the crosshair.</li>
 * </ul>
 * So the face a chip uncovers under the crosshair is skipped however the mouse jitters on it; leaving it and coming back
 * chips it; a sweep chips each new face once; a body moving under a still crosshair takes nothing. Stint writes its own
 * in segment 15. Client thread only. Internal.
 */
final class DragRule {

    /** A cell and the face the crosshair entered it by, in the grid's frame. */
    record Pair(int cell, Direction face) {
        Pair {
            Objects.requireNonNull(face, "face");
        }
    }

    private Pair seen;

    /** The press: whether to chip the pair under the crosshair (anything under it). */
    boolean press(final Pair current) {
        seen = null;
        return current != null;
    }

    /** A frame with the button held: whether to chip the pair under the crosshair now. */
    boolean frame(final Pair current, final boolean moved) {
        if (current != null && moved && !current.equals(seen)) return true;
        seen = current;
        return false;
    }

    /** A chip was taken: what the crosshair's ray meets now, after it, is the pair not to take again until it is left. */
    void chipped(final Pair after) {
        seen = after;
    }

    Pair seen() {
        return seen;
    }
}
