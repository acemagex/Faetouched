package dev.acemagex.wicket.others;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ConfigurationTask;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * The doors on a server that its players came by, for those who stand near and have Wicket themselves. All messages may be unknown to
 * the other side: a server or a player without Wicket is none the worse for it, and hears of nothing.
 */
public final class Doors {

    private static final String VERSION = "1";
    /** A game may hold more than one server: a world with guests in it, and one that a mod only draws with. */
    private static final Map<MinecraftServer, Porch> SERVERS = new ConcurrentHashMap<>();
    /** Who has said that they come by their door, until they are in the world. */
    private static final Set<Connection> COMING = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    /** In a player's own game: whether they come to this server out of their castle. */
    private static volatile BooleanSupplier comes = () -> false;
    /** Whoever shows them, in a player's own game. */
    private static volatile Consumer<DoorSeen> shows = m -> { };

    private Doors() {
    }

    private static void register(final RegisterPayloadHandlersEvent e) {
        final PayloadRegistrar to = e.registrar(VERSION).optional();
        to.configurationToClient(ByDoor.TYPE, ByDoor.CODEC, (m, c) -> c.reply(new CameByDoor(comes.getAsBoolean())));
        to.configurationToServer(CameByDoor.TYPE, CameByDoor.CODEC, (m, c) -> {
            if (m.yes()) COMING.add(c.connection());
            c.finishCurrentTask(Question.TYPE);
        });
        to.playToClient(DoorSeen.TYPE, DoorSeen.CODEC, (m, c) -> shows.accept(m));
    }

    /** They are asked while they join, and wait for nothing else: only then does the server put them into its world. */
    private record Question() implements ICustomConfigurationTask {

        private static final ConfigurationTask.Type TYPE = new ConfigurationTask.Type(ByDoor.TYPE.id());

        @Override
        public void run(final Consumer<CustomPacketPayload> sender) {
            sender.accept(new ByDoor());
        }

        @Override
        public ConfigurationTask.Type type() {
            return TYPE;
        }
    }

    public static void saidBy(final BooleanSupplier who) {
        comes = who;
    }

    public static void shownBy(final Consumer<DoorSeen> who) {
        shows = who;
    }

    /** On a server of any kind but the castle's own, and in the game of a player who has the castle switched on. */
    public static void listen(final IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, Doors::register);
        modBus.addListener(RegisterConfigurationTasksEvent.class, e -> {
            // whoever plays in their own world came from no other server
            if (!e.getListener().getConnection().isMemoryConnection() && e.getListener().hasChannel(ByDoor.TYPE)) e.register(new Question());
        });
        // with the same tick others are sent the player, and after whatever a server does with a newcomer's place
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p && COMING.remove(p.connection.getConnection())) came(p);
        });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            final Porch porch = e.getEntity() instanceof ServerPlayer p ? SERVERS.get(p.server) : null;
            if (porch != null) porch.leaves(e.getEntity().getUUID());
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> SERVERS.remove(e.getServer()));
    }

    private static void came(final ServerPlayer p) {
        // another mod may have sent them away as they came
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
