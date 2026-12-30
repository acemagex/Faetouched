package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.PlayerData;
import java.util.function.Consumer;

/**
 * Listeners on the client for a {@link PlayerData}'s value, so a HUD piece redraws when the server sends a new value
 * rather than polling. Implemented by Heddle only; reached through {@link HeddleClientApi#playerData()}. Client thread.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/player-data.md).
 */
public interface PlayerDataClient {

    /** Told each value the server sends for the local player, as it arrives (the stored copy follows a moment later). */
    <T> void onUpdate(PlayerData<T> data, Consumer<T> listener);

    /**
     * Told when the player leaves the world, respawns or changes dimension (each makes a new client player with no
     * values), after which {@code get} answers the empty value until the next send. After a respawn or travel the values
     * the server kept come back through {@link #onUpdate} a moment later; one not kept through death does not.
     */
    <T> void onCleared(PlayerData<T> data, Runnable listener);
}
