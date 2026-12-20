package dev.acemagex.heddle.api.client;

/**
 * A timed effect run started on this client only ({@link ClientEffects#start}). Implemented by Heddle only. Client thread.
 *
 * <p>Since 0.11.0 (api-sketch-0.11.md, section 4.3).
 */
public interface ClientEffectHandle {
    boolean live();

    void stop();
}
