package lobbydoor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;

/** One of the client's two sessions: the lobby or the save. While its values are not in the game's fields they lie here. */
final class Session {
    final String name;
    volatile Connection connection;
    /** The save's own server; the lobby's runs in another process. */
    volatile IntegratedServer server;
    volatile boolean closed;
    final Object[] values = new Object[Sessions.slots()];
    final List<Map<Object, Object>> maps = new ArrayList<>();
    /** What mods are not told, or may not send, before the player has crossed. Guarded by itself. */
    final Queue<Runnable> heldIn = new ArrayDeque<>();
    final Queue<Packet<?>> heldOut = new ArrayDeque<>();
    boolean holding = true;
    long ticks;

    Session(String name) {
        this.name = name;
        for (int i = 0; i < Sessions.maps(); i++) maps.add(new HashMap<>());
        for (int i = 0; i < values.length; i++) values[i] = Sessions.empty(i);
    }

    @Override public String toString() { return name; }
}
