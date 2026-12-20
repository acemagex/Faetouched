package dev.acemagex.heddle.api;

/**
 * Whether a target is still there ({@link TargetSpec#stillThere}). The cases are frozen.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public enum StillThere {
    THERE,
    GONE,
    /** What it needs to look at is not loaded: ask again when it is. */
    UNKNOWN
}
