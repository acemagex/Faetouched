package lobbydoor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Mods know one session. They hear of the save only when the player is in it: its join, its recipes and their own messages wait
 * here until then, in their order, and come after the lobby's farewell.
 */
public final class Held {
    /** What the game, the loader and Immersive Portals need to show the save's world at all. */
    private static final Set<String> AT_ONCE = Set.of("minecraft", "c", "neoforge", "imm_ptl", "iportal", "q_misc_util", "i");

    private Held() {}

    /** True: it waits. */
    public static boolean payload(ClientCommonPacketListener l, ClientboundCustomPayloadPacket p) {
        CustomPacketPayload.Type<?> t = p.payload().type();
        if (!(l instanceof ClientPacketListener) || AT_ONCE.contains(t.id().getNamespace())) return false;
        return hold(() -> NetworkRegistry.handleModdedPayload(l, p));
    }

    /** True: it waits. Asked in the session it belongs to. */
    public static boolean hold(Runnable r) {
        Session s = Sessions.of();
        if (s == null || s != Sessions.back) return false;
        synchronized (s.heldIn) {
            if (!s.holding) return false;
            s.heldIn.add(r);
            return true;
        }
    }

    /** After the crossing. A message that comes in meanwhile still queues behind the others. */
    static int release(Session s) {
        int n = 0;
        while (true) {
            List<Runnable> batch;
            synchronized (s.heldIn) {
                if (s.heldIn.isEmpty()) { s.holding = false; break; }
                batch = new ArrayList<>(s.heldIn);
                s.heldIn.clear();
            }
            for (Runnable r : batch) {
                try { r.run(); } catch (Throwable t) { Sessions.LOG.error("A mod failed on what had waited for it", t); }
                n++;
            }
        }
        List<Packet<?>> out;
        synchronized (s.heldOut) { out = new ArrayList<>(s.heldOut); s.heldOut.clear(); }
        for (Packet<?> p : out) s.connection.send(p);
        return n;
    }
}
