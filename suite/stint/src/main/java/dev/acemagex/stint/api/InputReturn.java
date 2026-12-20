package dev.acemagex.stint.api;

/** Whether a step's drawn inputs come back (data: {@code never}, {@code on_complete}). A failed stint loses them all; a failed step alone does not. Frozen. */
public enum InputReturn {
    NEVER,
    ON_COMPLETE
}
