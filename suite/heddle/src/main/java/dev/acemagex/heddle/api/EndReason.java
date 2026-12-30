package dev.acemagex.heddle.api;

/**
 * Why an activity ended: a fixed list, frozen (a new case comes only with a new major version), so an owner can carry it
 * in its own events. The Knack contract's list maps onto it: activated again is {@link #OWNER}, ran out is
 * {@link #EXPIRED}, death is {@link #DEATH}, a reload is {@link #RELOAD}.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md).
 */
public enum EndReason {
    /** The owner ended it ({@link Activity#end()}). */
    OWNER,
    /** The player's clock reached its end time ({@link BeginRequest#endsAt}). */
    EXPIRED,
    /** A higher-priority activity claimed what it claims, and its kind ends rather than pauses. */
    OUTRANKED,
    DEATH,
    LOGOUT,
    CHANGE_DIMENSION,
    /** The player left survival, for a survival-only kind. */
    GAME_MODE,
    /** A reload of the server's data. */
    RELOAD,
    /** Not touched for its kind's idle time. */
    IDLE,
    /** Farther from its anchor than its kind allows, or in another dimension. */
    TOO_FAR,
    /** Its kind is no longer registered (its mod was removed). */
    KIND_GONE
}
