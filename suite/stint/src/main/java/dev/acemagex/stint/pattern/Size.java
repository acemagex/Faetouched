package dev.acemagex.stint.pattern;

import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Vec3i;

/**
 * The size of a pattern in cells, and the cell indices Heddle's masks use for it ({@code (y * nz + z) * nx + x}). Pure.
 */
public record Size(int nx, int ny, int nz) {

    /** Cells a block side. */
    public static final int RESOLUTION = 16;
    /** The author's log: two blocks tall (his answer 132). */
    public static final Size LOG = new Size(RESOLUTION, 2 * RESOLUTION, RESOLUTION);

    public Size {
        if (nx < 1 || ny < 1 || nz < 1 || (long) nx * ny * nz > CellGrid.MAX_CELLS) throw new IllegalArgumentException("no such size: " + nx + " x " + ny + " x " + nz);
    }

    public static Size of(final CellMask m) {
        return new Size(m.nx(), m.ny(), m.nz());
    }

    public int cells() {
        return nx * ny * nz;
    }

    public int along(final int axis) {
        return axis == 0 ? nx : axis == 1 ? ny : nz;
    }

    public boolean inside(final int x, final int y, final int z) {
        return x >= 0 && y >= 0 && z >= 0 && x < nx && y < ny && z < nz;
    }

    public boolean inside(final Vec3i c) {
        return inside(c.getX(), c.getY(), c.getZ());
    }

    /** The index of a cell, or -1 off the log. */
    public int index(final int x, final int y, final int z) {
        return inside(x, y, z) ? (y * nz + z) * nx + x : -1;
    }

    public int index(final Vec3i c) {
        return index(c.getX(), c.getY(), c.getZ());
    }

    public Vec3i at(final int index) {
        return new Vec3i(index % nx, index / (nx * nz), index / nx % nz);
    }

    /** A mask of this size holding these cells (those off the log left out). */
    public CellMask mask(final IntList cells) {
        final CellGrid g = CellGrid.empty(RESOLUTION, nx, ny, nz);
        g.add(cells);
        return g.mask();
    }

    /** Every cell a mask holds, in index order. */
    public static IntList cells(final CellMask m) {
        final IntArrayList out = new IntArrayList();
        for (int i = 0; i < m.size(); i++) if (m.has(i)) out.add(i);
        return out;
    }

    /** The given cells that a mask holds. */
    public static IntList held(final CellMask m, final IntList cells) {
        final IntArrayList out = new IntArrayList();
        for (int i = 0; i < cells.size(); i++) if (m.has(cells.getInt(i))) out.add(cells.getInt(i));
        return out;
    }
}
