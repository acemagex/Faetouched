package dev.acemagex.stint.api;

/**
 * A step's state in a record. Frozen: a constant is added or removed only in a breaking release, so a switch over it
 * needs no default branch. A step that has left {@code PENDING} never returns to it by leaving and coming back.
 */
public enum StepState {
    /** Not yet played. */
    PENDING,
    /** Played, with a score from 0 to 1. */
    PASSED,
    /** Played and failed; what follows is the step's {@code on_fail} in the sequence. */
    FAILED,
    /** An optional step the stint moved past. */
    SKIPPED
}
