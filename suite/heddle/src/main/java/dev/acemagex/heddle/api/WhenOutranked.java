package dev.acemagex.heddle.api;

/** What a running activity does when a higher-priority one claims what it claims ({@link ActivityRules}). Since 0.7.0. */
public enum WhenOutranked {
    /** Pause, and resume when nothing running conflicts with it any more. */
    PAUSE,
    /** End, with {@link EndReason#OUTRANKED}. */
    END
}
