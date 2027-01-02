package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.door.Passes;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Between the castle and the world beside it. Nothing the player does in the castle reaches the world. What mods want to tell
 * the world waits until the player is there, and so does what the world tells mods: they know one session, and hear of this one
 * only once the player is in it, after the castle's farewell.
 */
public final class Guard {

    /** Named in the log once each. */
    private static final Set<String> CAUGHT = ConcurrentHashMap.newKeySet();

    private Guard() {
    }

    /** Asked for every message that any connection sends. */
    public static boolean maySend(final Connection c, final Packet<?> p) {
        final Session b = Sessions.back, a = Sessions.arriving;
        if (a != null && c == a.connection && p instanceof ServerboundCustomPayloadPacket m) return Passes.outOfMod(m.payload().type().id().getNamespace()) || !a.out.add(p);
        // mods speak to the world that they know, and the castle is none of theirs by then
        final Session k = Sessions.known;
        if (b != null && k != null && !k.isCastle() && c != k.connection && p instanceof ServerboundCustomPayloadPacket m && c.getPacketListener() instanceof ClientPacketListener) return Passes.outOfMod(m.payload().type().id().getNamespace());
        // until the world lets the player in, there is only the talk of joining
        if (b == null || c != b.connection || !(c.getPacketListener() instanceof ClientPacketListener)) return true;
        final boolean mod = p instanceof ServerboundCustomPayloadPacket;
        final String name = p instanceof ServerboundCustomPayloadPacket m ? m.payload().type().id().toString() : Passes.name(p.getClass());
        if (Sessions.of() != b) {
            if (CAUGHT.add(name)) Sessions.LOG.warn("Wicket: something in the castle spoke to the world beside it and was stopped: {}", name, new Throwable("from here"));
            return false;
        }
        if (p instanceof ServerboundCustomPayloadPacket m ? Passes.outOfMod(m.payload().type().id().getNamespace()) : Passes.out(name)) return true;
        // once nothing waits any more the player is there, and it may go
        return mod && !b.out.add(p);
    }

    /** A network thread begins or ends reading a message: what it does meanwhile is for that session. */
    public static void read(final Connection c, final boolean begin) {
        final Session b = Sessions.back;
        if (b == null) return;
        if (!begin) Sessions.reading(null);
        else if (c == b.connection) Sessions.reading(b);
        else if (c == Sessions.front.connection) Sessions.reading(Sessions.front);
    }

    /**
     * True: the mod hears of it when the player is there. These are read on a network thread, while the game takes its own
     * messages, the recipes among them, from its list of tasks. A mod relies on that order.
     *
     * <p>What they may hear at once is told on the game's own thread, in its turn there. With two sessions open a network thread that asks
     * the game for the player may find the other one's, or none while the castle is still being joined. NeoForge throws then, and that
     * would cut the line.
     */
    public static boolean waits(final ClientCommonPacketListener l, final ClientboundCustomPayloadPacket p) {
        if (!(l instanceof ClientPacketListener) || Passes.inToMod(p.payload().type().id().getNamespace(), p.payload().type().id().getPath())) return false;
        final Session s = beside();
        if (s == null) {
            if (Sessions.of() == null || Minecraft.getInstance().isSameThread()) return false;
            Minecraft.getInstance().execute(() -> NetworkRegistry.handleModdedPayload(l, p));
            return true;
        }
        if (!s.mute) s.in.addInTurn(Minecraft.getInstance(), () -> NetworkRegistry.handleModdedPayload(l, p), Runnable::run);
        return true;
    }

    /** The same for anything else that mods are told. Asked in the session it belongs to. */
    public static boolean waits(final Runnable r) {
        final Session s = beside();
        return s != null && (s.mute || s.in.add(r));
    }

    /** The same for the word that the player has joined. */
    public static boolean greets(final Runnable r) {
        final Session s = beside();
        return s != null && (s.mute || s.in.add(() -> {
            s.greeted = true;
            r.run();
        }));
    }

    /**
     * Nobody is told of the castle's recipes: nothing is made there, and whoever builds a book of them (JEI and EMI do) would build
     * it for the castle and then once more for the world, both while the player steps through the door.
     */
    public static boolean castlesRecipes() {
        final Session f = Sessions.front;
        return f != null && f.isCastle() && !Sessions.inBack();
    }

    /** The session that the asking thread works for, if mods don't know it, or are still being told what has waited there. */
    private static Session beside() {
        final Session s = Sessions.of();
        return s != null && (s == Sessions.arriving || s != Sessions.known) ? s : null;
    }
}
