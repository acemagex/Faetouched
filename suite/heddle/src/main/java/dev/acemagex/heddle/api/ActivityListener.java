package dev.acemagex.heddle.api;

/**
 * Told what the arbiter did to an activity of the kind it was registered with. Implemented by mods. Server thread.
 * Every method has an empty default, so a listener overrides only what it needs. A listener that throws is logged
 * and the arbiter goes on.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md).
 */
public interface ActivityListener {

    /** Paused, because {@code change.by()} outranked it on a shared claim. */
    default void paused(final ActivityChange change) {
    }

    /** Resumed, now that nothing running conflicts with it. */
    default void resumed(final ActivityChange change) {
    }

    /** Ended, for {@code change.reason()}. */
    default void ended(final ActivityChange change) {
    }

    /** At login, for each activity of this kind kept through logout, before the player's first tick. */
    default void restored(final ActivityChange change) {
    }
}
