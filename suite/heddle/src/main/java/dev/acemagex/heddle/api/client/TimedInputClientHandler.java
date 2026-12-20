package dev.acemagex.heddle.api.client;

/**
 * A timed input's client half, implemented by mods; registered in {@link RegisterHeddleClientEvent#timedInput} under the
 * same ID as its server half. Every method has an empty default and takes one record. Client thread. A handler that
 * throws is logged once and the timed input goes on.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 7). Documentation: suite/heddle/docs/timed-input.md.
 */
public interface TimedInputClientHandler {

    /** Whether it acts now; presses are judged and mining suppressed only while it holds. Default true. */
    default boolean engaged(final ClientTimedState state) {
        return true;
    }

    /** Whether it applies to this block; a press elsewhere is not a strike. Default true. */
    default boolean applies(final ClientTimedTarget target) {
        return true;
    }

    /** Begun, or begun again after a respawn, travel or login. */
    default void started(final ClientTimedState state) {
    }

    /** Ended, for any reason (and before a respawn or travel restarts it). */
    default void stopped(final ClientTimedState state) {
    }

    default void paused(final ClientTimedState state) {
    }

    default void resumed(final ClientTimedState state) {
    }

    /** Each client tick while it runs unpaused. */
    default void tick(final ClientTimedState state) {
    }

    /** Each beat as it passes (the quiet beat sound). */
    default void beat(final ClientBeat beat) {
    }

    /** Each judged press. */
    default void judged(final ClientJudged judged) {
    }
}
