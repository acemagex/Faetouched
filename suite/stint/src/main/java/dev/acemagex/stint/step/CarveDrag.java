package dev.acemagex.stint.step;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.Direction;

/**
 * Carving's drag rule (docs/api-sketch-0.7.md, 3.4), from the author's words: "The removal should be applied not to a
 * newly revealed pixel face that happens on the initial click, but to the next new face they aim at, when they move
 * their mouse", and his answer 93 "A": a face the drag uncovered may be chipped once the crosshair has left it and comes
 * back. A pure rule on a remembered pair, in a common package so a plain test runs it; the client half holds one per
 * held stroke. On the press, chip the pair under the crosshair; each later frame with the button down, chip only when
 * the pair under the crosshair differs from the one remembered and the ray moved since the last frame; after a chip,
 * remember the pair now under the ray ({@link #chipped}); on a frame with no chip, remember the pair under the
 * crosshair. So the face a chip uncovers under a still or jiggling crosshair is skipped, leaving and coming back chips
 * it, a sweep chips each new face once, and a body moving under a still crosshair takes nothing.
 *
 * <p>Since 0.12.2 (B-204) every face the stroke uncovered is skipped until the crosshair has been on it and left it, not
 * only the one met right after a chip: along a slanted look the ray goes from one uncovered face to the next inside the
 * hole it makes, and each was taken for a new one.
 */
public final class CarveDrag {

    /** A cell and the face the crosshair entered it by, in the grid's frame. */
    public record Pair(int cell, Direction face) {
        public Pair {
            Objects.requireNonNull(face, "face");
        }
    }

    private Pair seen;
    /** The pairs the crosshair has been on and left in this stroke. */
    private final Set<Pair> left = new HashSet<>();

    /** The press: whether to chip the pair under the crosshair (anything under it). */
    public boolean press(final Pair current) {
        seen = null;
        left.clear();
        return current != null;
    }

    /** A frame with the button held: whether to chip the pair under the crosshair now. */
    public boolean frame(final Pair current, final boolean moved) {
        return frame(current, moved, false);
    }

    /**
     * As {@link #frame(Pair, boolean)}; while this client's chips wait for the server ({@code predicting}), a frame that
     * finds nothing under the crosshair keeps the pair remembered, so the face a chip uncovered is not taken for a new
     * one when the server's word lands (the analyst's check, finding 5).
     */
    public boolean frame(final Pair current, final boolean moved, final boolean predicting) {
        return frame(current, moved, predicting, false);
    }

    /** As {@link #frame(Pair, boolean, boolean)}; {@code uncovered}: a chip of this stroke laid the face under the crosshair bare. */
    public boolean frame(final Pair current, final boolean moved, final boolean predicting, final boolean uncovered) {
        if (current != null && moved && !current.equals(seen) && (!uncovered || left.contains(current))) return true;
        if (current != null || !predicting) remember(current);
        return false;
    }

    private void remember(final Pair now) {
        if (seen != null && !seen.equals(now)) left.add(seen);
        seen = now;
    }

    /** A chip was taken: the pair the ray meets now, after it, is not taken again until the crosshair leaves it. */
    public void chipped(final Pair after) {
        remember(after);
    }

    public Pair seen() {
        return seen;
    }
}
