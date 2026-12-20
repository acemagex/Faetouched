package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Timed input: a beat with an owner, a start and an end, judged on the client from the press's own time, its hits
 * bounded and its results kept by the server, ordinary mining suppressed where it applies. Implemented by Heddle only;
 * reached through {@link HeddleApi#timedInputs()}. Server thread.
 *
 * <p>Since 0.7.0 (api-sketch-0.7.md, section 7). Documentation: suite/heddle/docs/timed-input.md.
 */
public interface TimedInputs {

    /**
     * Starts a timed input owned by a running activity, which must claim {@link Claims#BEAT} (and {@link Claims#ATTACK}
     * when the spec suppresses mining) and hold no timed input already; empty otherwise, or for an unregistered kind.
     * Heddle keeps the spec with the activity: pausing the activity pauses it, resuming starts a new run, ending the
     * activity ends it, and an activity kept through logout gets it back at login. One unpaused timed input per player at
     * a time follows from the claim.
     */
    Optional<TimedInput> start(ServerPlayer player, ResourceLocation kind, Activity owner, TimedInputSpec spec);

    /** The player's unpaused timed input, if any. */
    Optional<TimedInput> running(ServerPlayer player);

    /** Every timed input the player holds, paused ones included, in the order begun. */
    List<TimedInput> all(ServerPlayer player);
}
