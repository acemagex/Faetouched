package dev.acemagex.stint.pattern;

import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * Push/pull (docs/api-sketch-patterns.md, 4.7): the open patch of a face, and what moving it out or in by some layers
 * adds or takes. Each cell of the patch moves along a column of its own, which ends at the log's edge, where an adding one
 * meets wood, or where a taking one breaks through into a gap. Pure.
 */
public final class PatternFaces {

    private PatternFaces() {
    }

    /** Whether a cell is solid with nothing against that side of it; the log's edge is nothing. */
    private static boolean open(final CellMask cells, final Size size, final Vec3i c, final Direction face) {
        return size.inside(c) && cells.has(size.index(c)) && !solid(cells, size, c.relative(face));
    }

    private static boolean solid(final CellMask cells, final Size size, final Vec3i c) {
        return size.inside(c) && cells.has(size.index(c));
    }

    /** The cells of one layer whose {@code face} side is open and that join the first by edges, in index order; none where the first's is not. */
    public static IntList patch(final CellMask cells, final int cell, final Direction face) {
        final Size size = Size.of(cells);
        if (cell < 0 || cell >= size.cells() || !open(cells, size, size.at(cell), face)) return IntList.of();
        final IntOpenHashSet seen = new IntOpenHashSet();
        final IntArrayList out = new IntArrayList();
        seen.add(cell);
        out.add(cell);
        for (int i = 0; i < out.size(); i++) {
            final Vec3i c = size.at(out.getInt(i));
            for (final Direction d : Direction.values()) {
                if (d.getAxis() == face.getAxis()) continue;
                final Vec3i next = c.relative(d);
                if (open(cells, size, next, face) && seen.add(size.index(next))) out.add(size.index(next));
            }
        }
        out.sort(null);
        return out;
    }

    /** The cells {@code n} layers add in front of a patch ({@code adding}), or take, the patch's own layer first. */
    public static IntList layers(final CellMask cells, final IntList patch, final Direction face, final boolean adding, final int n) {
        final Size size = Size.of(cells);
        final IntArrayList out = new IntArrayList();
        for (int i = 0; i < patch.size(); i++) {
            final int many = column(cells, size, patch.getInt(i), face, adding, n);
            for (int k = 0; k < many; k++) out.add(size.index(step(size, patch.getInt(i), face, adding, k)));
        }
        out.sort(null);
        return out;
    }

    /** The most layers any cell of the patch can move. */
    public static int most(final CellMask cells, final IntList patch, final Direction face, final boolean adding) {
        final Size size = Size.of(cells);
        int most = 0;
        for (int i = 0; i < patch.size(); i++) most = Math.max(most, column(cells, size, patch.getInt(i), face, adding, Integer.MAX_VALUE));
        return most;
    }

    /** Where the patch stands once moved: for each of its cells the one whose {@code face} side is now the surface; none where a column broke through. */
    public static IntList moved(final CellMask cells, final IntList patch, final Direction face, final boolean adding, final int n) {
        final Size size = Size.of(cells);
        final IntArrayList out = new IntArrayList();
        for (int i = 0; i < patch.size(); i++) {
            final int many = column(cells, size, patch.getInt(i), face, adding, n);
            final Vec3i at = size.at(patch.getInt(i)).relative(adding ? face : face.getOpposite(), many);
            if (adding ? size.inside(at) : solid(cells, size, at)) out.add(size.index(at));
        }
        return out;
    }

    /** The {@code k}th cell of a column, 0 first: an adding one begins in front of the patch, a taking one at it. */
    private static Vec3i step(final Size size, final int cell, final Direction face, final boolean adding, final int k) {
        return size.at(cell).relative(adding ? face : face.getOpposite(), adding ? k + 1 : k);
    }

    private static int column(final CellMask cells, final Size size, final int cell, final Direction face, final boolean adding, final int n) {
        int k = 0;
        while (k < n) {
            final Vec3i at = step(size, cell, face, adding, k);
            if (!size.inside(at) || solid(cells, size, at) == adding) break;
            k++;
        }
        return k;
    }
}
