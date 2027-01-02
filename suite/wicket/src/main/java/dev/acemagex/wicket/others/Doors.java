package dev.acemagex.wicket.others;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The doors on a server that its players came by, for those who stand near and have Wicket themselves. Both messages may be unknown to
 * the other side: a server or a player without Wicket is none the worse for it, and hears of nothing.
 */
public final class Doors {

    private static final String VERSION = "1";
    /** A game may hold more than one server: a world with guests in it, and one that a mod only draws with. */
    private static final Map<MinecraftServer, Porch> SERVERS = new ConcurrentHashMap<>();
    /** Whoever shows them, in a player's own game. */
    private static volatile Consumer<DoorSeen> shows = m -> { };

    private Doors() {
    }

    private static void register(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar to = e.registrar(VERSION).optional();
        to.playToServer(CameByDoor.TYPE, CameByDoor.CODEC, (m, c) -> {
            if (c.player() instanceof ServerPlayer p) came(p);
        });
        to.playToClient(DoorSeen.TYPE, DoorSeen.CODEC, (m, c) -> shows.accept(m));
    }

    public static void shownBy(final Consumer<DoorSeen> who) {
        shows = who;
    }

    /** On a server of any kind but the castle's own, and in the game of a player who has the castle switched on. */
    public static void listen(final IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, Doors::register);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            final Porch porch = e.getEntity() instanceof ServerPlayer p ? SERVERS.get(p.server) : null;
            if (porch != null) porch.leaves(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> SERVERS.remove(e.getServer()));
    }

    private static void came(final ServerPlayer p) {
        // they may have left while their word was waiting for the server's thread
        if (p.server.getPlayerList().getPlayer(p.getUUID()) != p) return;
        SERVERS.computeIfAbsent(p.server, s -> new Porch()).comes(person(p), p.getYRot());
    }

    private static Porch.Person person(final ServerPlayer p) {
        return new Porch.Person(p.getUUID(), p.level().dimension(), p.position(), p.isAlive() && !p.isSpectator(), p.connection.hasChannel(DoorSeen.TYPE));
    }

    private static void tick(final MinecraftServer s) {
        final Porch porch = SERVERS.get(s);
        if (porch == null || porch.isEmpty()) return;
        for (final Porch.Word w : porch.tick(s.getPlayerList().getPlayers().stream().map(Doors::person).toList())) {
            final ServerPlayer to = s.getPlayerList().getPlayer(w.to());
            if (to != null) PacketDistributor.sendToPlayer(to, new DoorSeen(w.door(), w.turn(), land(w), w.sill(), w.yaw()));
        }
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<Level> land(final Porch.Word w) {
        return (ResourceKey<Level>) w.land();
    }
}
