package dev.acemagex.lode.gen;

/**
 * What the planner may read of one chunk, for one ore, in the chunk's local coordinates: x and z from 0 to 15, y from
 * {@link #minY()} to {@link #maxY()} exclusive. The planner never asks outside those bounds (the margin keeps it in,
 * sketch section 4). The game's version reads a {@code LevelChunk}; the tests' version is an in-memory grid.
 */
public interface ChunkView {

    /** The lowest y of the chunk (inclusive). */
    int minY();

    /** One above the highest y of the chunk (exclusive). */
    int maxY();

    /** The index of the ore's first host line that holds this block, or -1 if none does. */
    int hostLine(int x, int y, int z);

    /** Whether the block is cover: a full block you cannot see through, no fluid, does not fall or melt, not a vein. */
    boolean cover(int x, int y, int z);

    /**
     * 0 if the block is no vein block; otherwise the spacing its vein keeps (a vein planned earlier in this pass: its
     * ore's; a vein block already in the chunk: the largest spacing of any ore that places that block).
     */
    int veinSpacing(int x, int y, int z);

    /** Whether the block is a vein block of any ore: in the chunk already, or part of a vein planned for it earlier. */
    default boolean vein(final int x, final int y, final int z) {
        return veinSpacing(x, y, z) > 0;
    }

    /** Whether the ore may start a vein here (its biomes). */
    boolean biome(int x, int y, int z);
}
