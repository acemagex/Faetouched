package dev.acemagex.heddle.zone;

import java.util.Objects;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/**
 * What a held zone's watch expects at each watched position, and the comparison that finds a disturbance: pure, over any
 * kind of state (the game's block states in play; strings in plain tests). A position not yet seen (its chunk was not
 * loaded) takes what is first found there, with no disturbance. After a disturbance the found state is what is expected,
 * so one change gives one notice. States are compared by identity (block states are canonical). Internal.
 *
 * @param <S> a state
 */
final class WatchGrid<S> {

    private final BoundingBox box;
    private final Object[] expected;

    WatchGrid(final BoundingBox box) {
        this.box = Objects.requireNonNull(box, "box");
        final long volume = (long) box.getXSpan() * box.getYSpan() * box.getZSpan();
        if (volume > dev.acemagex.heddle.api.ZoneWatches.MAX_VOLUME) {
            throw new IllegalArgumentException("a watch covers at most " + dev.acemagex.heddle.api.ZoneWatches.MAX_VOLUME + " positions, not " + volume);
        }
        this.expected = new Object[(int) volume];
    }

    BoundingBox box() {
        return box;
    }

    int size() {
        return expected.length;
    }

    boolean contains(final int x, final int y, final int z) {
        return box.isInside(x, y, z);
    }

    /** The index of a position inside the box. */
    int index(final int x, final int y, final int z) {
        return ((y - box.minY()) * box.getZSpan() + (z - box.minZ())) * box.getXSpan() + (x - box.minX());
    }

    /** The position of an index, as {x, y, z}. */
    int[] at(final int index) {
        final int xs = box.getXSpan();
        final int zs = box.getZSpan();
        return new int[] { box.minX() + index % xs, box.minY() + index / (xs * zs), box.minZ() + (index / xs) % zs };
    }

    void expect(final int index, final S state) {
        expected[index] = Objects.requireNonNull(state, "state");
    }

    @SuppressWarnings("unchecked")
    @Nullable
    S expected(final int index) {
        return (S) expected[index];
    }

    /**
     * Compares what is found now with what is expected: null when nothing changed (or the position was not yet seen,
     * when the found state is taken as expected); else the state expected before, the found state now being expected.
     */
    @Nullable
    S compare(final int index, final S found) {
        Objects.requireNonNull(found, "found");
        @SuppressWarnings("unchecked") final S was = (S) expected[index];
        expected[index] = found;
        if (was == null || was == found) return null;
        return was;
    }
}
