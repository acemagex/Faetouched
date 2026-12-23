package dev.acemagex.heddle.api;

/**
 * What a chunk hold does now.
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public enum HoldState {
    /** Its chunks are kept loaded and ticking, with nobody near. */
    HELD,
    /** It waits for room under the server's caps: nothing keeps its chunks loaded, and no time passes for it while they are away. */
    FROZEN
}
