package dev.acemagex.heddle.api;

import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Collision and outline shapes from cells, the same on both sides (knowledge/archive/suite-api-sketches/heddle/api-sketch-0.13.md, section 8): a
 * workpiece block builds its shape from the grid its block entity holds, on the server and on every client, so a client's prediction of
 * its own player's movement agrees with the server. Pure: it reads the mask and builds a shape, no game state. Call it on
 * a change and cache the result (a shape is immutable). Implemented by Heddle only.
 *
 * <p><b>How:</b> vanilla's {@code VoxelShape} is a grid of full or empty cells ({@code DiscreteVoxelShape}) and the
 * coordinates of its grid lines. This fills a {@link BitSetDiscreteVoxelShape} of (resolution / grain) a side straight
 * from the cells and wraps it with evenly spaced lines: the same solid vanilla's own joins of the same boxes would make
 * (a join keeps only the grid lines in use, so not the same structure), built in one pass (NeoForge 21.1.265's {@code ArrayVoxelShape} has a protected constructor taking the lines; its
 * evenly spaced {@code CubeVoxelShape} cannot be made outside its package). Collision looks a grid line up by binary
 * search and walks only the cells a moving box sweeps, so a 16-a-side shape is not thousands of box tests.
 *
 * <p>Since 0.13.0.
 */
public final class CellShapes {

    private CellShapes() {
    }

    /** The part of the cells inside one block, exact to the cell (the author's answer 96). */
    public static VoxelShape blockShape(final CellMask cells, final int bx, final int by, final int bz) {
        return blockShape(cells, bx, by, bz, 1);
    }

    /**
     * The part of the cells inside one block of them (block {@code bx, by, bz}, each {@code resolution} cells a side),
     * in the block's own 0 to 1 space. {@code grain} 1 is exact to the cell; a larger grain that divides the resolution
     * merges each grain-cubed group of cells into one, solid while any of its cells is. Empty when no cell of the block
     * is solid, the full block when every one is.
     *
     * @throws IllegalArgumentException when the block lies outside the cells, or the grain does not divide the resolution
     */
    public static VoxelShape blockShape(final CellMask cells, final int bx, final int by, final int bz, final int grain) {
        final int res = cells.resolution();
        if (grain < 1 || res % grain != 0) throw new IllegalArgumentException("a grain divides the cells' resolution " + res + ": not " + grain);
        // compared by division, so a huge block index cannot overflow into a valid-looking one
        if (bx < 0 || by < 0 || bz < 0 || bx >= cells.nx() / res || by >= cells.ny() / res || bz >= cells.nz() / res) {
            throw new IllegalArgumentException("block " + bx + ", " + by + ", " + bz + " is not whole inside cells of " + cells.nx() + " x " + cells.ny() + " x " + cells.nz());
        }
        final int n = res / grain;
        final BitSetDiscreteVoxelShape grid = new BitSetDiscreteVoxelShape(n, n, n);
        int filled = 0;
        for (int y = 0; y < n; y++) {
            for (int z = 0; z < n; z++) {
                for (int x = 0; x < n; x++) {
                    if (any(cells, bx * res + x * grain, by * res + y * grain, bz * res + z * grain, grain)) {
                        grid.fill(x, y, z);
                        filled++;
                    }
                }
            }
        }
        if (filled == 0) return Shapes.empty();
        if (filled == n * n * n) return Shapes.block();
        final double[] lines = new double[n + 1];
        for (int i = 0; i <= n; i++) lines[i] = (double) i / n;
        return new GridShape(grid, lines);
    }

    private static boolean any(final CellMask cells, final int x0, final int y0, final int z0, final int grain) {
        for (int y = y0; y < y0 + grain; y++) {
            for (int z = z0; z < z0 + grain; z++) {
                for (int x = x0; x < x0 + grain; x++) if (cells.has(x, y, z)) return true;
            }
        }
        return false;
    }

    /** Vanilla's array shape with evenly spaced lines on every axis. */
    private static final class GridShape extends ArrayVoxelShape {
        GridShape(final DiscreteVoxelShape grid, final double[] lines) {
            super(grid, lines, lines, lines);
        }
    }
}
