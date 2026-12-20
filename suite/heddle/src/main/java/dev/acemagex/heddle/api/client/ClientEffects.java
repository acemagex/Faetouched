package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.EffectCall;

/**
 * The effect slot on this client (H7): plays an effect at once, on this client only (a chip flying under the player's
 * own hit, before the server's word); the server then sends it to the others with
 * {@code Effects.play(level, call, except)}. Implemented by Heddle only. Client thread only.
 *
 * <p>Since 0.10.0.
 */
public interface ClientEffects {
    void play(EffectCall call);

    /** Plays a run once on this client ({@code ticks} 0; refused otherwise). Since 0.11.0. */
    void play(dev.acemagex.heddle.api.EffectRun run);

    /**
     * Starts a timed run on this client only ({@code ticks} 1 or more; refused otherwise). A mod that starts a run here
     * at once and on the server for the others ({@code Effects.start(level, run, except)}) stops both handles itself.
     * Since 0.11.0.
     */
    ClientEffectHandle start(dev.acemagex.heddle.api.EffectRun run);
}
