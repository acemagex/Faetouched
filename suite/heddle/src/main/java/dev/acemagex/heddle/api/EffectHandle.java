package dev.acemagex.heddle.api;

/**
 * A timed effect run started on the server ({@link Effects#start}). Ends by itself after its ticks, or when stopped; ends
 * when its entity anchor's entity is removed, when its level unloads, and (a run on a player) when that player respawns
 * or changes dimension. Implemented by Heddle only. Server thread.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 4.2).
 */
public interface EffectHandle {
    EffectRun run();

    boolean live();

    /** The ticks left, 0 once ended. */
    int ticksLeft();

    /** Ends the run on every client playing it. */
    void stop();
}
