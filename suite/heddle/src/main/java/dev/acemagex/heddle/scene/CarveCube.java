package dev.acemagex.heddle.scene;

import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/**
 * Heddle's test handler's chip, the same on the client (its outline, its prediction) and the server (its replay)
 * (0.13.0, api-sketch-0.13.md, section 10.2; Stint's own rule comes in segment 15): a chip of size n at a cell and the
 * face it was taken by (in the grid's frame) is the n by n by n cube going n cells into the wood from that face, across
 * the face's two other axes, an even size leaning toward the side of the cell the crosshair is on; it takes every solid
 * cell inside it, buried ones and the staff's included (the author's answers 94 and 95: nothing refuses a staff cell).
 * The size and the lean ride in the chip's tag: bits 0 and 1 the size (1 to 3), bit 2 the lean along the face's first
 * other axis, bit 3 along its second (1: toward the lower side). Bit 4 makes the chip a plane instead (0.14.0, B-183, the
 * author's planing): every solid cell of the layer through the aimed cell at right angles to the face's normal, across
 * the whole grid ({@link CellGrid#layer}), staff cells included; the size and lean bits are then unused. Pure. Internal.
 */
public final class CarveCube {

    /** The tag bit that makes a chip a plane (0.14.0). */
    public static final int PLANE = 16;

    private CarveCube() {
    }

    /** Whether a chip's tag makes it a plane. */
    public static boolean plane(final int tag) {
        return (tag & PLANE) != 0;
    }

    /** A chip's tag from its size and where in the cell the crosshair is (fractions 0 to 1 along the face's two other axes). */
    public static int tag(final int size, final double fracA, final double fracB) {
        final int s = Math.max(1, Math.min(3, size));
        return s | (fracA < 0.5 ? 4 : 0) | (fracB < 0.5 ? 8 : 0);
    }

    /** A chip's tag from its size and the point the crosshair hit, in cell units: the lean from where in its cell the point is. */
    public static int tag(final int size, final Direction face, final net.minecraft.world.phys.Vec3 cellPoint) {
        final int[] other = otherAxes(face);
        final double[] p = {cellPoint.x, cellPoint.y, cellPoint.z};
        return tag(size, p[other[0]] - Math.floor(p[other[0]]), p[other[1]] - Math.floor(p[other[1]]));
    }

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

    /** The cube's lowest corner and its size along each axis, in cells, as {x0, y0, z0, n}: the box the outline draws. */
    static int[] corner(final int cx, final int cy, final int cz, final Direction face, final int tag) {
        final int n = size(tag);
        final int[] c = {cx, cy, cz};
        final int[] normal = {face.getStepX(), face.getStepY(), face.getStepZ()};
        final int axis = face.getAxis().ordinal();
        // n cells into the wood: away from the face's outward normal
        if (normal[axis] > 0) c[axis] -= n - 1;
        final int[] other = otherAxes(face);
        final boolean[] lean = {(tag & 4) != 0, (tag & 8) != 0};
        for (int i = 0; i < 2; i++) c[other[i]] += -((n - 1) / 2) - (n % 2 == 0 && lean[i] ? 1 : 0);
        return new int[] {c[0], c[1], c[2], n};
    }

    /** The cells a chip takes: every solid cell of its cube. */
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

    /** The box round a chip's whole cube, in cell units (for its outline). */
    public static AABB box(final CellGrid grid, final CellChip chip) {
        if (plane(chip.tag())) return layerBox(grid, chip);
        final int[] k = corner(grid.x(chip.cell()), grid.y(chip.cell()), grid.z(chip.cell()), chip.face(), chip.tag());
        return new AABB(k[0], k[1], k[2], k[0] + k[3], k[1] + k[3], k[2] + k[3]);
    }

    /** The aimed cell's coordinate along the face's axis: which layer a plane takes. */
    private static int along(final CellGrid grid, final CellChip chip) {
        final int c = chip.cell();
        return switch (chip.face().getAxis()) {
            case X -> grid.x(c);
            case Y -> grid.y(c);
            case Z -> grid.z(c);
        };
    }

    /**
     * A plane's box: one cell thick along the face's axis, and across it the bounds of the layer's solid cells (the whole
     * grid's width when the layer is empty), so the outline hugs the wood the plane would take.
     */
    static AABB layerBox(final CellGrid grid, final CellChip chip) {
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

    /**
     * A workpiece's grid roughed down near the staff (B-183, for the author's "a staff, conveniently"): full inside the
     * staff's bounds grown by {@code margin} cells across (x and z; its full height kept), empty outside.
     */
    public static CellGrid rough(final CellGrid staff, final int margin) {
        int x0 = Integer.MAX_VALUE;
        int z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int z1 = Integer.MIN_VALUE;
        for (int i = 0; i < staff.size(); i++) {
            if (!staff.solid(i)) continue;
            x0 = Math.min(x0, staff.x(i));
            x1 = Math.max(x1, staff.x(i));
            z0 = Math.min(z0, staff.z(i));
            z1 = Math.max(z1, staff.z(i));
        }
        final CellGrid g = CellGrid.empty(staff.resolution(), staff.nx(), staff.ny(), staff.nz());
        final IntArrayList on = new IntArrayList();
        for (int y = 0; y < g.ny(); y++) {
            for (int z = Math.max(0, z0 - margin); z <= Math.min(g.nz() - 1, z1 + margin); z++) {
                for (int x = Math.max(0, x0 - margin); x <= Math.min(g.nx() - 1, x1 + margin); x++) on.add(g.index(x, y, z));
            }
        }
        g.add(on);
        return g;
    }

    /**
     * The second trial's placeholder staff, laid out in fractions of the grid so any size gets the same shape: a shaft two
     * cells square (at 16 a block) from near the floor to 85% of the height, a knob four cells across on top of it to 94%,
     * and a ring a third of the way up, four cells across.
     */
    public static CellGrid staff(final int res, final int nx, final int ny, final int nz) {
        final CellGrid g = CellGrid.empty(res, nx, ny, nz);
        final IntArrayList on = new IntArrayList();
        final double cx = nx / 2.0;
        final double cz = nz / 2.0;
        for (int y = 0; y < ny; y++) {
            final double fy = (y + 0.5) / ny;
            for (int z = 0; z < nz; z++) {
                for (int x = 0; x < nx; x++) {
                    final double dx = Math.abs(x + 0.5 - cx) / res;
                    final double dz = Math.abs(z + 0.5 - cz) / res;
                    final boolean shaft = fy > 0.05 && fy < 0.85 && dx < 1.0 / 16 && dz < 1.0 / 16;
                    final boolean knob = fy >= 0.85 && fy < 0.94 && dx < 2.0 / 16 && dz < 2.0 / 16;
                    final boolean ring = Math.abs(fy - 0.33) < 0.5 / ny + 1e-9 && dx < 2.5 / 16 && dz < 2.5 / 16;
                    if (shaft || knob || ring) on.add(g.index(x, y, z));
                }
            }
        }
        g.add(on);
        return g;
    }
}
