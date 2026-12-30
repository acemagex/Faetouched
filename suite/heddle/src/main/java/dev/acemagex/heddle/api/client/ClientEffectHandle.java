package dev.acemagex.heddle.api.client;

/**
 * A timed effect run started on this client only ({@link ClientEffects#start}). Implemented by Heddle only. Client thread.
 *
 * <p>Since 0.11.0 (suite/heddle/docs/scenes-picking-and-effects.md).
 */
public interface ClientEffectHandle {
    boolean live();

    void stop();
}
