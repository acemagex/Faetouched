package lobbydoor;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** Nothing the player does in the lobby may reach the save, and what mods want to tell the save waits until the player is there. */
public final class Guard {
    /** What keeps the line alive and the world coming. None of it is an act of the player's. */
    private static final Set<String> TECHNICAL = Set.of("ServerboundAcceptTeleportationPacket", "ServerboundChunkBatchReceivedPacket", "ServerboundKeepAlivePacket", "ServerboundPongPacket",
            "ServerboundClientInformationPacket", "ServerboundConfigurationAcknowledgedPacket", "ServerboundFinishConfigurationPacket", "ServerboundResourcePackPacket", "ServerboundCookieResponsePacket");
    private static final Set<String> TECHNICAL_NAMESPACES = Set.of("minecraft", "c", "neoforge");
    static final Map<String, AtomicInteger> SENT = new ConcurrentSkipListMap<>(), ARRIVED = new ConcurrentSkipListMap<>();
    /** Planted fault: false lets everything through, to show that the count at the save's server sees it. */
    static volatile boolean on = true;

    private Guard() {}

    private static String root(Packet<?> p) {
        Class<?> c = p.getClass();
        while (c.getEnclosingClass() != null) c = c.getEnclosingClass();
        return c.getSimpleName();
    }
    private static boolean technical(Packet<?> p) {
        return p instanceof ServerboundCustomPayloadPacket c ? TECHNICAL_NAMESPACES.contains(c.payload().type().id().getNamespace()) : TECHNICAL.contains(root(p));
    }
    private static String name(Packet<?> p) { return p instanceof ServerboundCustomPayloadPacket c ? "payload " + c.payload().type().id() : root(p); }
    private static void count(Map<String, AtomicInteger> m, String k) { m.computeIfAbsent(k, x -> new AtomicInteger()).incrementAndGet(); }

    /** Asked for every packet any connection sends. */
    public static boolean maySend(Connection c, Packet<?> p) {
        Session b = Sessions.back;
        if (b == null || c != b.connection || !(c.getPacketListener() instanceof ClientPacketListener)) return true;
        boolean own = Sessions.of() == b, technical = technical(p), payload = p instanceof ServerboundCustomPayloadPacket;
        count(SENT, (!own ? "leak " : technical ? "passed " : payload ? "held " : "dropped ") + name(p));
        if (!own) Sessions.LOG.error("LEAK CAUGHT on the way to {}: {} from {}", b, name(p), caller());
        if (!on || own && technical) return true;
        if (own && payload) synchronized (b.heldOut) { b.heldOut.add(p); }
        return false;
    }

    /** Counted where the save's server receives, without knowing what the client's guard did. */
    public static void arrived(Connection c, Packet<?> p) {
        Session b = Sessions.back;
        if (b == null || b.server == null || !(c.getPacketListener() instanceof ServerGamePacketListenerImpl g) || g.player.server != b.server) return;
        count(ARRIVED, (technical(p) ? "technical " : "action ") + name(p));
    }

    /** A network thread begins or ends reading a packet. */
    public static void read(Connection c, boolean begin) {
        Session b = Sessions.back;
        if (b == null) return;
        if (!begin) Sessions.reading(null);
        else if (c == b.connection) Sessions.reading(b);
        else if (c == Sessions.front.connection) Sessions.reading(Sessions.front);
    }

    private static String caller() {
        return StackWalker.getInstance().walk(s -> s.map(f -> f.getClassName() + "." + f.getMethodName())
                .filter(n -> !n.startsWith("lobbydoor.") && !n.startsWith("net.minecraft.network.Connection")).limit(5).toList()).toString();
    }

    static void report(String label) {
        long leaks = SENT.keySet().stream().filter(k -> k.startsWith("leak")).count(), acts = ARRIVED.keySet().stream().filter(k -> k.startsWith("action")).count();
        Out.line("guard", "label", label, "leaks", leaks, "actionsAtTheSave", acts, "sent", SENT, "arrived", ARRIVED);
        SENT.clear();
        ARRIVED.clear();
    }
}
