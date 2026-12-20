package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PlayerData;
import dev.acemagex.heddle.api.client.PlayerDataClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import org.slf4j.Logger;

/**
 * Heddle's {@link PlayerDataClient}: listeners by definition, told from {@link PlayerData}'s sync handler through the
 * hook installed here, and on leaving the world. Each listener runs in its own try. Internal.
 */
final class PlayerDataListeners implements PlayerDataClient {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<PlayerData<?>, List<Consumer<Object>>> updates = new HashMap<>();
    private final Map<PlayerData<?>, List<Runnable>> cleared = new HashMap<>();

    void install() {
        PlayerData.installClientHook(this::received);
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized <T> void onUpdate(final PlayerData<T> data, final Consumer<T> listener) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(listener, "listener");
        updates.computeIfAbsent(data, d -> new ArrayList<>()).add(v -> listener.accept((T) v));
    }

    @Override
    public synchronized <T> void onCleared(final PlayerData<T> data, final Runnable listener) {
        Objects.requireNonNull(data, "data");
        cleared.computeIfAbsent(data, d -> new ArrayList<>()).add(Objects.requireNonNull(listener, "listener"));
    }

    private void received(final PlayerData<?> data, final Object value) {
        final List<Consumer<Object>> ls;
        synchronized (this) {
            ls = List.copyOf(updates.getOrDefault(data, List.of()));
        }
        for (final Consumer<Object> l : ls) {
            try {
                l.accept(value);
            } catch (final RuntimeException e) {
                LOG.error("Heddle: a listener on {} failed", data.id(), e);
            }
        }
    }

    /** The player left the world. */
    void clearAll() {
        final List<Map.Entry<PlayerData<?>, List<Runnable>>> all;
        synchronized (this) {
            all = List.copyOf(cleared.entrySet());
        }
        for (final Map.Entry<PlayerData<?>, List<Runnable>> e : all) {
            for (final Runnable r : List.copyOf(e.getValue())) {
                try {
                    r.run();
                } catch (final RuntimeException ex) {
                    LOG.error("Heddle: a cleared listener on {} failed", e.getKey().id(), ex);
                }
            }
        }
    }
}
