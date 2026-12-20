package dev.acemagex.heddle.api.client;

/**
 * Where the crosshair's hover of a pick volume is: entering it, moving on it (each frame its point moves), leaving it.
 * <b>Not frozen:</b> a switch over it needs a default branch.
 *
 * <p>Since 0.10.0.
 */
public enum HoverPhase {
    ENTER, MOVE, LEAVE
}
