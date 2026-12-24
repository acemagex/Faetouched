package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Carving's rules, pure and the same on the client (the chip's outline, its prediction) and the server (its replay)
 * (docs/api-sketch-0.7.md, sections 3.4 and 3.5). Written from the specification of Heddle's test handler
 * (suite/heddle/docs/api-sketch-0.13.md, 10.2), which Stint may not name (rule 2), and tested against the same cases:
 * a chip of size n at a cell and the face it was taken by (in the grid's frame) is the n by n by n cube going n cells
 * into the material from that face, across the face's two other axes, an even size leaning toward the side of the cell
 * the crosshair is on; it takes every solid cell inside it, buried ones and the guide's included (the author's answers
 * 94 and 95: nothing refuses a guide cell). The tag packs the size in bits 0 and 1 (1 to 3), the lean along the face's
 * first other axis in bit 2 and along its second in bit 3 (1: toward the lower side), as Heddle's test handler packs it.
 * Bit 4 makes the chip a plane (Heddle 0.14.0's planing, B-183): the whole layer through the aimed cell, one cell thick.
 */
public final class Carving {

    /** Planing's tag bit (the bit Heddle 0.14.0's test handler uses, B-183). */
    public static final int PLANE = 16;
    /** Toward the lower side of the face's first, and of its second, other axis. */
    private static final int LEAN_A = 4;
    private static final int LEAN_B = 8;

    private Carving() {
    }

    /** A chip's tag from its size and where in the cell the crosshair is (fractions 0 to 1 along the face's two other axes). */
    public static int tag(final int size, final double fracA, final double fracB) {
        final int s = Math.max(1, Math.min(3, size));
        return s | (fracA < 0.5 ? LEAN_A : 0) | (fracB < 0.5 ? LEAN_B : 0);
    }

    /** A chip's tag from its size and the point the crosshair hit, in cell units of the grid's frame. */
    public static int tag(final int size, final Direction face, final Vec3 cellPoint) {
        final int[] other = otherAxes(face);
        final double[] p = {cellPoint.x, cellPoint.y, cellPoint.z};
        return tag(size, p[other[0]] - Math.floor(p[other[0]]), p[other[1]] - Math.floor(p[other[1]]));
    }

    /** The chip's size, 1 to 3. */
    public static int size(final int tag) {
        return Math.max(1, Math.min(3, tag & 3));
    }

    /** The face's two other axes, in the order the lean bits name them: x -> (y, z), y -> (x, z), z -> (x, y). */
    static int[] otherAxes(final Direction face) {
        return switch (face.getAxis()) {
            case X -> new int[] {1, 2};
            case Y -> new int[] {0, 2};
            case Z -> new int[] {0, 1};
        };
    }

    /** The cube's lowest corner and its side, in cells, as {x0, y0, z0, n}. */
    static int[] corner(final int cx, final int cy, final int cz, final Direction face, final int tag) {
        final int n = size(tag);
        final int[] c = {cx, cy, cz};
        final int[] normal = {face.getStepX(), face.getStepY(), face.getStepZ()};
        final int axis = face.getAxis().ordinal();
        // n cells into the material: away from the face's outward normal
        if (normal[axis] > 0) c[axis] -= n - 1;
        final int[] other = otherAxes(face);
        final boolean[] lean = {(tag & LEAN_A) != 0, (tag & LEAN_B) != 0};
        for (int i = 0; i < 2; i++) c[other[i]] += -((n - 1) / 2) - (n % 2 == 0 && lean[i] ? 1 : 0);
        return new int[] {c[0], c[1], c[2], n};
    }

    /** Whether a chip's tag makes it a plane (Heddle 0.14.0's planing, B-183: the same bit its test handler uses). */
    public static boolean plane(final int tag) {
        return (tag & PLANE) != 0;
    }

    /** A plane's tag: one layer, taken on the press only. */
    public static int planeTag() {
        return 1 | PLANE;
    }

    /** The coordinate of a chip's cell along its face's axis: the layer a plane takes. */
    static int along(final CellGrid grid, final CellChip chip) {
        final int c = chip.cell();
        return switch (chip.face().getAxis()) {
            case X -> grid.x(c);
            case Y -> grid.y(c);
            case Z -> grid.z(c);
        };
    }

    /**
     * The cells a chip takes: every solid cell of its cube, in y, z, x order; for a plane (since 0.7.0 on Heddle 0.14.0)
     * the whole layer through the aimed cell square to the face's normal (the author's planing: the whole slice, one layer
     * thick, staff cells taken like wood); none for a cell outside the grid.
     */
    public static IntList cells(final CellGrid grid, final CellChip chip) {
        final IntArrayList out = new IntArrayList();
        if (!grid.inside(chip.cell())) return out;
        if (plane(chip.tag())) return grid.layer(chip.face().getAxis(), along(grid, chip));
        final int[] k = corner(grid.x(chip.cell()), grid.y(chip.cell()), grid.z(chip.cell()), chip.face(), chip.tag());
        for (int y = k[1]; y < k[1] + k[3]; y++) {
            for (int z = k[2]; z < k[2] + k[3]; z++) {
                for (int x = k[0]; x < k[0] + k[3]; x++) if (grid.solid(x, y, z)) out.add(grid.index(x, y, z));
            }
        }
        return out;
    }

    /**
     * The same chip on a grid turned about its upright middle, where its cell is {@code cell} (0.20.0): it takes the same cells
     * there. The two lean bits go with the sides they lean toward.
     */
    public static CellChip turned(final CellChip chip, final int cell, final Rotation r) {
        final Direction face = r.rotate(chip.face());
        final int[] from = otherAxes(chip.face());
        final int[] to = otherAxes(face);
        int tag = chip.tag() & ~(LEAN_A | LEAN_B);
        for (int i = 0; i < 2; i++) {
            final boolean low = (chip.tag() & (i == 0 ? LEAN_A : LEAN_B)) != 0;
            final Direction side = r.rotate(Direction.fromAxisAndDirection(Direction.Axis.VALUES[from[i]], low ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE));
            if (side.getAxisDirection() == Direction.AxisDirection.NEGATIVE) tag |= side.getAxis().ordinal() == to[0] ? LEAN_A : LEAN_B;
        }
        return new CellChip(cell, face, tag);
    }

    /**
     * The box round a chip's whole cube, in cell units (its outline). A plane's: one cell thick along the face's axis, and
     * across it the bounds of the layer's solid cells (the whole grid's width when the layer is empty), as Heddle's.
     */
    public static AABB box(final CellGrid grid, final CellChip chip) {
        if (plane(chip.tag())) {
            final int axis = chip.face().getAxis().ordinal();
            final int at = along(grid, chip);
            final IntList cells = grid.layer(chip.face().getAxis(), at);
            final int[] lo = {0, 0, 0};
            final int[] hi = {grid.nx(), grid.ny(), grid.nz()};
            if (!cells.isEmpty()) {
                lo[0] = lo[1] = lo[2] = Integer.MAX_VALUE;
                hi[0] = hi[1] = hi[2] = Integer.MIN_VALUE;
                for (int i = 0; i < cells.size(); i++) {
                    final int c = cells.getInt(i);
                    final int[] p = {grid.x(c), grid.y(c), grid.z(c)};
                    for (int a = 0; a < 3; a++) {
                        lo[a] = Math.min(lo[a], p[a]);
                        hi[a] = Math.max(hi[a], p[a] + 1);
                    }
                }
            }
            lo[axis] = at;
            hi[axis] = at + 1;
            return new AABB(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]);
        }
        final int[] k = corner(grid.x(chip.cell()), grid.y(chip.cell()), grid.z(chip.cell()), chip.face(), chip.tag());
        return new AABB(k[0], k[1], k[2], k[0] + k[3], k[1] + k[3], k[2] + k[3]);
    }

    /** A guide from half-open boxes {x0, y0, z0, x1, y1, z1} in cells, clipped to the grid; plus extra cells (a resolution-1 guide's blocks). */
    public static CellMask guide(final int resolution, final int nx, final int ny, final int nz, final List<int[]> boxes, final IntList extra) {
        final CellGrid g = CellGrid.empty(resolution, nx, ny, nz);
        final IntArrayList on = new IntArrayList();
        for (final int[] b : boxes) {
            for (int y = Math.max(0, b[1]); y < Math.min(ny, b[4]); y++) {
                for (int z = Math.max(0, b[2]); z < Math.min(nz, b[5]); z++) {
                    for (int x = Math.max(0, b[0]); x < Math.min(nx, b[3]); x++) on.add(g.index(x, y, z));
                }
            }
        }
        for (int i = 0; i < extra.size(); i++) if (g.inside(extra.getInt(i))) on.add(extra.getInt(i));
        g.add(on);
        return g.mask();
    }

    /** How many of these removed cells are the guide's (a ruin when more than none). */
    public static int guideHits(final CellMask guide, final IntList removed) {
        int n = 0;
        for (int i = 0; i < removed.size(); i++) if (guide.has(removed.getInt(i))) n++;
        return n;
    }

    /** How many of the guide's cells the grid still holds. */
    public static int guideLeft(final CellGrid grid, final CellMask guide) {
        int n = 0;
        for (int i = 0; i < guide.size(); i++) if (guide.has(i) && grid.solid(i)) n++;
        return n;
    }

    /**
     * Whether the guide is free: no solid cell outside the guide shares a face with a solid guide cell ("until it is
     * free": no cell outside the pattern is connected to it; with every guide cell present, a connection must pass a
     * face between a guide cell and a cell outside it). Diagonal contact does not hold it.
     */
    public static boolean free(final CellGrid grid, final CellMask guide) {
        for (int i = 0; i < grid.size(); i++) {
            if (!guide.has(i) || !grid.solid(i)) continue;
            final int x = grid.x(i);
            final int y = grid.y(i);
            final int z = grid.z(i);
            for (final Direction d : Direction.values()) {
                final int j = grid.index(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
                if (j >= 0 && grid.solid(j) && !guide.has(j)) return false;
            }
        }
        return true;
    }
}
