package dev.acemagex.heddle.api;

import net.minecraft.resources.ResourceLocation;

/**
 * A running timed input. Implemented by Heddle only. The same object lasts across a respawn, a change of dimension and
 * a pause, so an owner may key its records by it; after it ends, {@link #running()} answers false. Server thread.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/timed-input.md).
 */
public interface TimedInput {

    /** Its handler's ID. */
    ResourceLocation kind();

    /** The activity that holds it. */
    Activity owner();

    TimedInputSpec spec();

    /**
     * When the current run began, on the player's clock (a respawn, travel or resume starts a new run); its first beat
     * falls one period later. -1 while paused (no run).
     */
    long startedAt();

    boolean running();

    /** Stops it: its unresolved beats go to the owner as NOT_PLAYED, then {@code ended} with STOPPED. */
    void stop();
}
