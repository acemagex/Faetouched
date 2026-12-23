package dev.acemagex.effluvia.engine;

/**
 * The only way the engine reads and writes gas. It names nothing of Minecraft, so the engine runs in a plain test, and
 * it hides where gas is kept: today a cloud block, later perhaps a table for gas inside another block.
 *
 * <p>A cell is one number: a gas's index times 16 plus its layers (1 to 8), or one of {@link #AIR}, {@link #BLOCKED} and
 * {@link #PERMEABLE}.
 */
public interface CellAccess {

    int AIR = -1;
    /** Holds no gas and lets none by: a solid block, a chunk that is not ticking, or outside the build height. */
    int BLOCKED = -2;
    /** Holds no gas itself, but gas passes straight through it. */
    int PERMEABLE = -3;
    int MAX_LAYERS = 8;

    int read(int x, int y, int z);

    /**
     * Makes the cell hold {@code cell}, which is a gas code or {@link #AIR}. The caller passes what it last read there, so
     * a change of layers alone can be sent more cheaply than a cloud that appears or goes.
     *
     * @return whether the world took the write
     */
    boolean write(int x, int y, int z, int cell, int had);

    /**
     * Turns a full cell of a gas that settles into its fluid.
     *
     * @return whether the world took it
     */
    boolean settle(int x, int y, int z, int gas);

    static int gas(final int gas, final int layers) {
        if (gas < 0 || layers < 1 || layers > MAX_LAYERS) {
            throw new IllegalArgumentException("no such cell: gas " + gas + ", layers " + layers);
        }
        return gas << 4 | layers;
    }

    static int gasOf(final int cell) {
        return cell < 0 ? -1 : cell >> 4;
    }

    static int layersOf(final int cell) {
        return cell < 0 ? 0 : cell & 15;
    }
}
