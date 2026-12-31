package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Slots;
import dev.acemagex.wicket.door.Waiting;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;

/** One of the game's two sessions: the castle or the world. While its values are not in the game's fields they lie here. */
final class Session {

    static final String CASTLE = "castle";

    final String name;
    final Slots.Kept kept;
    volatile Connection connection;
    /** The world's own server; the castle's runs in another process. */
    volatile IntegratedServer server;
    /** Its tasks are thrown away from here on. */
    volatile boolean closed;
    /** Mods have been told that the player has joined it. Before that they may be told nothing else, and no picture may be drawn of it. */
    boolean greeted;
    /** What mods are not told, and may not send, before the player has gone through the door. */
    final Waiting<Runnable> in = new Waiting<>();
    final Waiting<Packet<?>> out = new Waiting<>();

    Session(final String name, final Slots.Kept kept) {
        this.name = name;
        this.kept = kept;
    }

    boolean isCastle() {
        return name.equals(CASTLE);
    }

    @Override
    public String toString() {
        return name;
    }
}
