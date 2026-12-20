package dev.acemagex.heddle.api;

/**
 * A timed input's server half, implemented by mods; registered in {@link RegisterHeddleEvent#timedInput}. Server thread.
 * Every method takes one record. A handler that throws is logged and the timed input goes on.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 7). Documentation: suite/heddle/docs/timed-input.md.
 */
public interface TimedInputHandler {

    /**
     * Whether it acts now (Knack: the held stack carries this knack). Asked on the server at each hit and at each left
     * click that would start mining (for the suppression). Default true.
     */
    default boolean engaged(final TimedState state) {
        return true;
    }

    /** Whether it applies to this block (Knack: what the strike may break; Stint: the target's members). Default true. */
    default boolean applies(final TimedTarget target) {
        return true;
    }

    /** A hit inside a window, after the server's bound. The owner decides what it does. */
    void hit(TimedHit hit);

    /** Results in beat order, batched (at most 20 a call, and all that remain before {@link #ended}). Default: ignored. */
    default void results(final TimedResults results) {
    }

    /** It ended. Default: nothing. */
    default void ended(final TimedEnd end) {
    }
}
