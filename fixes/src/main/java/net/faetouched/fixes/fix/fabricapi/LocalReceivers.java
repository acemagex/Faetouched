package net.faetouched.fixes.fix.fabricapi;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Fabric's networking for NeoForge keeps, for every kind of packet, who wants it for which player's connection. Fabric's own
 * forgets a connection with its end; the NeoForge port only when the mod asks, and mods made for Fabric have no reason to.
 */
public final class LocalReceivers {

    /** One table for each kind of packet that a mod asked for. The kinds stay for the whole game, so nothing here grows. */
    private static final List<Map<?, ?>> TABLES = new CopyOnWriteArrayList<>();

    private LocalReceivers() {
    }

    /** Takes the place of a new, still empty table. The game's and the server's thread both write to it. */
    public static <K, V> Map<K, V> table() {
        Map<K, V> table = new ConcurrentHashMap<>();
        TABLES.add(table);
        return table;
    }

    public static void forget(Predicate<Object> listener) {
        for (Map<?, ?> table : TABLES) {
            table.keySet().removeIf(listener);
        }
    }
}
