package dev.acemagex.heddle.api.client;

/**
 * Outlines of blocks in the world (since 0.12.0): each outline's 12 edges drawn as lines in a pass of its own, after the
 * translucent terrain, on Heddle's own buffer source (so, under Iris, nothing held back for its flush is drawn over it).
 * An outline asked to be seen through everything ({@link BlockOutline#through()}) is drawn with no depth test, over
 * terrain, water, glass, block entities and mobs; particles, weather and the hand are drawn after it. The player's
 * client setting {@code outline_through} in {@code heddle-client.toml} (default true), when false, draws every outline
 * depth tested instead. Implemented by Heddle only; reached through {@link HeddleClientApi#outlines()}. Client thread
 * only.
 *
 * <p>Since 0.12.0 (B-171; suite/stint/docs/api-sketch-0.5.md, section 3).
 */
public interface BlockOutlines {

    /** Shows an outline in the client's current level until it is removed or the level changes. */
    OutlineHandle show(BlockOutline outline);

    /**
     * Shows an outline of a set of block faces in the client's current level until it is removed or the level changes
     * (since 0.15.0, B-185): see {@link FaceOutline}. Its set can be replaced through the handle.
     */
    FaceOutlineHandle showFaces(FaceOutline outline);
}
