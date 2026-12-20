package dev.acemagex.heddle.api;

import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/**
 * The one way a suite mod sends data loaded on the server to clients. Registered in {@link RegisterHeddleEvent}.
 *
 * <p>Heddle sends the channel's whole value to a player when they join and to every player after {@code /reload},
 * after the reload listeners have run. The value is made at send time by the owner's function of the running
 * server. Keep it under 64 KiB: Heddle refuses to send one whose encoding passes 1,000,000 bytes. A client that does
 * not know the channel skips it.
 *
 * <p>Implemented by Heddle only: a mod calls it and never implements it (it may gain methods in any release).
 *
 * @param <T> the value's type
 */
public interface SyncChannel<T> {

    ResourceLocation id();

    /**
     * On the client: the last value received, empty before the first and after leaving a server. On a dedicated
     * server: always empty.
     */
    Optional<T> clientValue();

    /** Runs on the client's main thread each time a value arrives. */
    void onClientUpdate(Consumer<T> listener);

    /**
     * Since 0.6.0: told on the client when the value is cleared (leaving a world), after every channel is empty.
     * "Cleared" is also the state before the first value arrives, so a subscriber builds nothing until
     * {@link #onClientUpdate}. The listener may not be null.
     */
    void onClientCleared(Runnable listener);

    /** Sends the value again to every player now, outside a reload. */
    void push(MinecraftServer server);
}
