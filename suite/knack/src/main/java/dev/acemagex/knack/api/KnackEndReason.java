package dev.acemagex.knack.api;

/** Why a run ended: a fixed list (the contract's four, and what the arbiter adds). <b>Frozen:</b> changes only with a
 *  new major version, so a caller may switch over it without a default. Since 0.1.0. */
public enum KnackEndReason {
    /** A toggle switched off by its player. */
    ACTIVATED_AGAIN,
    /** Its end time came. */
    RAN_OUT,
    DEATH,
    /** A {@code /reload} of the server's data. */
    RELOAD,
    /** The player left survival. */
    GAME_MODE,
    /** Ended by an outranking activity (Knack's kinds pause instead, so only a later kind would). */
    OUTRANKED,
    /** Ended by code ({@code KnackRun.stop()}, a command, a script), or by Knack: when another mode replaced it, when an
     *  outcome took its knack off the tool, or when its activation cost could not be taken after it began; and, since
     *  0.3.2, when the timed strike (gone since 0.4.0) outlived every stack carrying it for its {@code tool_gone_seconds} (B-157). */
    STOPPED,
    /** Its knack's file, or a behaviour that still runs it this way, no longer exists at login. */
    GONE
}
