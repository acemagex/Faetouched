package dev.acemagex.stint.api;

/** Why a step resolved. Frozen. */
public enum StepReason {
    /** Its type passed it. */
    PASSED,
    /** Its type failed it. */
    FAILED,
    /** An optional step moved past when the next required step resolved, or skipped by its own step type. */
    SKIPPED,
    /** Resolved because its player left it (a beat's unplayed beats scored as missed). */
    LEFT,
    /** A time-gated step's deadline passed. */
    DEADLINE_PASSED,
    /** An operator's {@code /stint complete}. */
    COMPLETED_BY_COMMAND
}
