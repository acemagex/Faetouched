package net.faetouched.fixes.fix.commonnetworking;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fix {@code commonnetworking_packet_queue}. Common Network 1.0.21 keeps packets registered before its own
 * common setup in {@code private static final Map QUEUED_PACKET_MAP = new HashMap<>()}
 * ({@code DelayedPacketRegistrationHandler}), and {@code registerPacket} puts into it with no lock. Icarus
 * registers while Sparkweave is constructed and JourneyMap while it is constructed itself. NeoForge constructs
 * mods on several threads and orders two of them only when a dependency asks for an order, which none of these
 * does, so both can put at the same moment and an entry can be lost. Common setup then copies the map without
 * it, and the first send of that packet throws "packet not registered on the server": with Icarus's
 * {@code SyncConfigValuesPacket} the player could not enter the world (B-205, 2026-12-16).
 *
 * <p>The map becomes a concurrent one. Nothing else needs a lock: the copy runs in common setup, which starts
 * once every mod is constructed, and no mod in the pack registers after that.
 */
public final class PacketQueue {

    private PacketQueue() {
    }

    /** A map with {@code queue}'s entries that several threads can put into at once. */
    public static <K, V> Map<K, V> concurrent(Map<K, V> queue) {
        return new ConcurrentHashMap<>(queue);
    }
}
