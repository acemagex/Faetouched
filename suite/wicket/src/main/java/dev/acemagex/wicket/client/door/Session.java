package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Slots;
import dev.acemagex.wicket.door.Vigil;
import dev.acemagex.wicket.door.Waiting;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.phys.Vec3;

/** One of the game's two sessions: the castle or the world. While its values are not in the game's fields they lie here. */
final class Session {

    static final String CASTLE = "castle";

    final String name;
    final Slots.Kept kept;
    volatile Connection connection;
    /** The world's own server; the castle's runs in another process. */
    volatile IntegratedServer server;
    /** Its line is cut: what was read from it and still lies on the game's list is not run any more. What its server asks for still is. */
    volatile boolean cut;
    /** Its tasks are thrown away from here on. */
    volatile boolean closed;
    /** The player has played it and left: its server has ended and mods have heard of it. Only its land is still here. */
    boolean left;
    /** Mods have been told that the player has joined it. Before that they may be told nothing else, and no picture may be drawn of it. */
    boolean greeted;
    /** EMI filled its book while the player left this world. Until the castle was there the game had no land at all, so part of the book is missing. */
    boolean bookHasHoles;
    /** What is still to be built for it while the player walks in the hall. Null: nothing, or nothing yet. */
    Groups groups;
    /** Mods were told that the player has left it, though its server may still be at work. */
    boolean gone;
    /** Mods have taken leave of this castle, and it goes on all the same. What it says to them is lost: they know another session. */
    volatile boolean mute;
    /** What mods are not told, and may not send, before the player has gone through the door. */
    final Waiting<Runnable> in = new Waiting<>();
    final Waiting<Packet<?>> out = new Waiting<>();
    /** What may happen to its player while they still walk in the castle. */
    final Vigil vigil = new Vigil();
    /** How they moved when they began to stand still. Only the world's own thread asks. */
    Vec3 rest;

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
