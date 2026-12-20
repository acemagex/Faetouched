package dev.acemagex.knack.api;

/** Which of Knack's two activity kinds a run takes. Not frozen. Since 0.1.0. */
public enum RunningKind {
    /** {@code knack:run}: claims nothing, so any number run beside each other. */
    PLAIN,
    /** {@code knack:mode}: claims {@code heddle:attack} and {@code heddle:beat} at priority 10, paused when outranked. */
    MODE
}
