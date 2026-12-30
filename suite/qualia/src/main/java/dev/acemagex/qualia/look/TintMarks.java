package dev.acemagex.qualia.look;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * Which entities the swap gave a recoloured texture, so the wrap knows the colour is already in the texture and tints
 * nothing (suite/qualia/docs/look-tints.md; before 0.7.0 the wrap's own marks told Qualia's layer when to draw the wash).
 * A small stack, not one field: a layer of a recoloured mob may draw another entity through the dispatcher, whose swap
 * and wrap push and take their own mark above the outer one. Marks are matched by identity, from the top; a take
 * removes the match and everything above it (marks of render calls whose wrap never ran). Cleared each frame and capped.
 * Touched on the render thread only, so not synchronised. Generic, so plain JUnit tests it. Internal.
 *
 * @param <T> an entity
 */
public final class TintMarks<T> {

    /** At this many marks the stack is cleared before the next push: unpaired marks never pile up. */
    public static final int CAP = 16;

    private final ArrayDeque<T> marks = new ArrayDeque<>();

    /** The swap gave this entity a recoloured texture. */
    public void push(final T entity) {
        if (marks.size() >= CAP) marks.clear();
        marks.addLast(entity);
    }

    /** The wrap for this entity: whether its texture was recoloured in this render call; takes its mark and every mark above it. */
    public boolean take(final T entity) {
        boolean found = false;
        for (final Iterator<T> it = marks.descendingIterator(); it.hasNext(); ) {
            if (it.next() == entity) {
                found = true;
                break;
            }
        }
        if (!found) return false;
        while (!marks.isEmpty()) if (marks.pollLast() == entity) break;
        return true;
    }

    /** At the start of each frame. */
    public void clear() {
        marks.clear();
    }

    public int size() {
        return marks.size();
    }
}
