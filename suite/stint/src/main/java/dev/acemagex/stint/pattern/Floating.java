package dev.acemagex.stint.pattern;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/**
 * Cells off the log, before they are placed (docs/api-sketch-patterns.md, 4.5): a selection lifted to be moved, turned or
 * mirrored, or a copy pasted. It keeps the cells as they were picked up, one {@link Turn} and one move, and works its place
 * out from those each time, so no number of turns drifts. Immutable and pure.
 *
 * @param cells the cells as picked up, in the log's coordinates
 * @param moved how far the piece was moved, before it is kept inside the log
 * @param lifted the log's cells it leaves when placed (none for a copy)
 */
public record Floating(Size size, List<Vec3i> cells, Turn turn, Vec3i moved, IntList lifted) {

    public Floating {
        if (cells.isEmpty()) throw new IllegalArgumentException("a floating piece has cells");
        cells = List.copyOf(cells);
        lifted = IntList.of(lifted.toIntArray());
    }

    /** A selection picked up to be moved: placing it takes its cells from where they were. */
    public static Floating lift(final Size size, final IntList selection) {
        return new Floating(size, at(size, selection), Turn.NONE, Vec3i.ZERO, selection);
    }

    /** A copy, over the place it was copied from: placing it takes nothing away. */
    public static Floating paste(final Size size, final IntList copied) {
        return new Floating(size, at(size, copied), Turn.NONE, Vec3i.ZERO, IntList.of());
    }

    private static List<Vec3i> at(final Size size, final IntList cells) {
        final List<Vec3i> out = new ArrayList<>(cells.size());
        for (int i = 0; i < cells.size(); i++) out.add(size.at(cells.getInt(i)));
        return out;
    }

    /** Turned about its own centre. */
    public Floating rotate(final Direction.Axis axis, final int quarters) {
        return new Floating(size, cells, turn.then(Turn.about(axis, quarters)), moved, lifted);
    }

    /** Mirrored about its own centre. */
    public Floating mirror(final Direction.Axis axis) {
        return new Floating(size, cells, turn.then(Turn.mirror(axis)), moved, lifted);
    }

    /** Moved from where it is shown. */
    public Floating move(final Vec3i by) {
        return new Floating(size, cells, turn, shown().offset(by), lifted);
    }

    /**
     * Where every cell stands now, off the log or not. A cell's centre is turned about the piece's centre in doubled
     * coordinates; where the two cannot both sit on whole cells the piece goes to the lower side, alike for every cell.
     */
    public List<Vec3i> places() {
        final Vec3i by = shown();
        final List<Vec3i> out = turned();
        out.replaceAll(c -> c.offset(by));
        return out;
    }

    /** The cells of the log it lands on. */
    public IntList placed() {
        final IntArrayList out = new IntArrayList();
        for (final Vec3i c : places()) if (size.inside(c)) out.add(size.index(c));
        return out;
    }

    /** How many of its cells are off the log (only where the piece is longer than the log there). */
    public int outside() {
        return cells.size() - placed().size();
    }

    private List<Vec3i> turned() {
        final int[][] b = bounds(cells);
        final int[] pivot = {b[0][0] + b[1][0] + 1, b[0][1] + b[1][1] + 1, b[0][2] + b[1][2] + 1};
        final List<Vec3i> out = new ArrayList<>(cells.size());
        for (final Vec3i c : cells) {
            final Vec3i r = turn.apply(new Vec3i(2 * c.getX() + 1 - pivot[0], 2 * c.getY() + 1 - pivot[1], 2 * c.getZ() + 1 - pivot[2]));
            out.add(new Vec3i(Math.floorDiv(r.getX() + pivot[0] - 1, 2), Math.floorDiv(r.getY() + pivot[1] - 1, 2), Math.floorDiv(r.getZ() + pivot[2] - 1, 2)));
        }
        return out;
    }

    /** The move as shown: kept inside the log along each axis the piece fits. */
    private Vec3i shown() {
        final int[][] b = bounds(turned());
        final int[] m = {moved.getX(), moved.getY(), moved.getZ()};
        for (int a = 0; a < 3; a++) {
            if (b[1][a] - b[0][a] + 1 > size.along(a)) continue;
            m[a] = Math.max(-b[0][a], Math.min(size.along(a) - 1 - b[1][a], m[a]));
        }
        return new Vec3i(m[0], m[1], m[2]);
    }

    /** {lowest, highest} cell on each axis. */
    private static int[][] bounds(final List<Vec3i> cells) {
        final int[][] b = {{Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE}};
        for (final Vec3i c : cells) {
            final int[] p = {c.getX(), c.getY(), c.getZ()};
            for (int a = 0; a < 3; a++) {
                b[0][a] = Math.min(b[0][a], p[a]);
                b[1][a] = Math.max(b[1][a], p[a]);
            }
        }
        return b;
    }
}
