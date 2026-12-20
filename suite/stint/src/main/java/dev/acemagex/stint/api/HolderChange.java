package dev.acemagex.stint.api;

/** What a {@link LiveHolder} tells (Stint 0.9.0). Open: a constant may be added in a minor release, so a switch over it needs a default branch. */
public enum HolderChange {
    /** The player joined the party, or took up a session nobody held. */
    JOINED,
    /** The player's own session ended: too far, death, logout, travel, leaving survival, outranked, or another target touched. */
    LEFT
}
