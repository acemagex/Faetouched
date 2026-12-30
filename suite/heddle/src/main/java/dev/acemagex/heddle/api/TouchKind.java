package dev.acemagex.heddle.api;

/**
 * The kinds of touch "may this action touch this block?" is asked for: {@link #BREAK} (every break through
 * {@link PlayerActions#breakBlock}, and since 0.9.0 a player's break and an explosion) and, since 0.9.0, {@link #PLACE}
 * (a placement and a fluid); the others are named so a {@link TouchGuard} written today already receives them when later
 * versions ask. Not frozen: a switch over it needs a default branch (0.9.0 added {@code PLACE}).
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
public enum TouchKind {
    BREAK,
    EXTRACT,
    INSERT,
    INTERACT,
    /** A block placed, or a block a fluid makes (since 0.9.0, from the game's events: {@link TouchOrigin#GAME}). */
    PLACE
}
