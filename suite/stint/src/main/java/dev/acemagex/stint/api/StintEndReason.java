package dev.acemagex.stint.api;

/**
 * Why a stint ended. Frozen. There is no "abandoned": no player can end a stint (the author, choice C3: "A stint should
 * not be abandonable, unless it is failed. You can't un-mine the ore."). A disturbed held zone is {@code FAILED}, its
 * cause in the end's detail.
 */
public enum StintEndReason {
    /** Its last required step resolved. */
    COMPLETED,
    /** Its data's failure, or its held zone disturbed; its inputs are lost. */
    FAILED,
    /** Its target is gone (a member broken by a creative player or a command, an entity killed). */
    TARGET_GONE,
    /** An operator's {@code /stint reset}: the target is released with its drawn numbers kept. */
    RESET_BY_COMMAND
}
