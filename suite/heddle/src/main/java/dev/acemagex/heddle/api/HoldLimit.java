package dev.acemagex.heddle.api;

/**
 * Which cap a frozen hold waits for ({@code heddle-server.toml}, {@code [chunk_holds]}).
 *
 * <p>Since 0.22.0. Documentation: suite/heddle/docs/chunk-holds.md.
 */
public enum HoldLimit {
    /** None: the hold is {@link HoldState#HELD}. */
    NONE,
    /** Its player has as many held places as one player may ({@code per_player}). */
    PLAYER,
    /** The server has as many held places as it allows ({@code per_server}). */
    SERVER
}
