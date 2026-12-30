package dev.acemagex.heddle.api;

import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.resources.ResourceLocation;

/**
 * A running activity, as the arbiter holds it. Implemented by Heddle only. A handle stays valid until its activity ends,
 * across the player's respawn; after that {@link #running()} answers false and {@link #touch()} and {@link #end()} do
 * nothing. Server thread only.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/activities.md).
 */
public interface Activity {

    ResourceLocation kind();

    /** The owner's own key: a knack's ID, a stint target's identity. */
    String key();

    boolean paused();

    /** When it began, on the player's clock. */
    long begunAt();

    /** When it ends by itself, on the player's clock, if it does. */
    OptionalLong endsAt();

    Optional<ActivityAnchor> anchor();

    boolean running();

    /** "Still active": resets its idle time-out. */
    void touch();

    /** Ends it, by its owner ({@link EndReason#OWNER}). */
    void end();

    /**
     * Since 0.21.0: {@link #end()}, with the owner's own word for why ("activated_again", "command"), which its listener
     * reads in {@link ActivityChange#note()}. Heddle never reads it, saves it or sends it.
     */
    void end(String note);
}
