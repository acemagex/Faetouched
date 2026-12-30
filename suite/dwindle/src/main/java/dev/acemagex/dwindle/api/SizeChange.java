package dev.acemagex.dwindle.api;

/** What came of asking a player to become small or to grow. */
public enum SizeChange {
    /** Done, on the spot or moved aside by less than a step. */
    DONE,
    /** Grown a step or two away, where there was room that the player could see. */
    MOVED,
    /** Grown at a place where they had room before: the newest one, or where they shrank. */
    BACK,
    /** Grown where they would wake after a death, since there was no room anywhere else. */
    HOME,
    /** They have that size already. */
    ALREADY,
    /** Dwindle has no part in it, or none any more, and something else keeps them small. */
    STILL_SMALL,
    /** Not while riding. */
    RIDING,
    /** Not while asleep. */
    SLEEPING,
    /** Not when dead. */
    DEAD,
    /** Not as a spectator. */
    SPECTATOR
}
