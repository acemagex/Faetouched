package dev.acemagex.wicket.client.door;

import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import dev.acemagex.wicket.door.Hooks;
import java.lang.reflect.Field;
import java.net.SocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.LevelLoadStatusManager;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The world beside the castle: opened and joined step by step from the game's tick, and closed again, while the player walks about in the castle. */
public final class Beside {

    /** What a world does beside the castle. READY: its land is there and drawn. */
    enum Stage { NONE, STARTING, JOINING, JOINED, READY, CLOSING }

    /** The land is waited for this long at most, and then taken as it is. */
    private static final long LONGEST_WAIT_NS = 60_000_000_000L;

    /**
     * Whether a world that is opened in the castle opens beside it. Off: there is no way through to it yet, so worlds open as
     * they always did. The trial turns it on.
     */
    static volatile boolean open;

    private static volatile Stage stage = Stage.NONE;
    private static long since;
    private static int chunks;
    private static int steady;
    private static boolean told;

    private Beside() {
    }

    public static Stage stage() {
        return stage;
    }

    private static void stage(final Stage s) {
        stage = s;
        Sessions.LOG.info("Wicket: the world beside the castle: {}, after {} ms", s, (System.nanoTime() - since) / 1_000_000);
    }

    /** Asked for once. With the switch off nothing here is ever called. */
    public static void listen(final IEventBus modBus) {
        if (!Hooks.hold()) return;
        modBus.addListener(RegisterClientReloadListenersEvent.class, e -> e.registerReloadListener((ResourceManagerReloadListener) Sessions::reloaded));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        // the player of the world stands still on both sides until they are there: gravity, water and hunger would change the save
        NeoForge.EVENT_BUS.addListener(EntityTickEvent.Pre.class, e -> {
            if (Sessions.back == null) return;
            if (e.getEntity() instanceof ServerPlayer p && Sessions.isBeside(p.server) || e.getEntity() instanceof LocalPlayer && Sessions.inBack()) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(EntityInvulnerabilityCheckEvent.class, e -> {
            if (Sessions.back != null && e.getEntity() instanceof ServerPlayer p && Sessions.isBeside(p.server)) e.setInvulnerable(true);
        });
    }

    /** The way into the castle has begun. */
    public static void enter() {
        if (open) Sessions.enter();
    }

    // ---------------------------------------------------------------- opening

    /**
     * The last step of the game's own way of opening a world: every question about it has been asked and answered (a repair, a
     * backup, experimental settings), and its data is read. True: it opens beside the castle. False: as it always did, which
     * is also the answer when something here fails before its server exists.
     */
    public static boolean take(final LevelStorageSource.LevelStorageAccess access, final PackRepository packs, final WorldStem stem, final boolean created) {
        final Minecraft mc = Minecraft.getInstance();
        if (!open || Sessions.front == null || Sessions.back != null || mc.level == null || mc.getConnection() == null) return false;
        since = System.nanoTime();
        told = false;
        final Session s;
        try {
            Sessions.front.connection = mc.getConnection().getConnection();
            OtherMods.forgetTheCastlesSettings();
            access.saveDataTag(stem.registries().compositeAccess(), stem.worldData());
            final Field f = Minecraft.class.getDeclaredField("authenticationService");
            f.setAccessible(true);
            final Services services = Services.create((YggdrasilAuthenticationService) f.get(mc), mc.gameDirectory);
            services.profileCache().setExecutor(mc);
            GameProfileCache.setUsesAuthentication(false);
            s = Sessions.openBack();
            // known before its thread runs: whoever asks from there gets the right session
            final IntegratedServer server = MinecraftServer.spin(thread -> s.server = new IntegratedServer(thread, mc, access, packs, stem, services, LoggerChunkProgressListener::createFromGameruleRadius));
            Sessions.in(s, () -> Sessions.useServer(server));
        } catch (final Exception e) {
            Sessions.LOG.error("Wicket: the world could not be opened beside the castle, so it opens in the game's own way", e);
            if (Sessions.back != null) Sessions.dropBack();
            return false;
        }
        newWorld = created;
        stage(Stage.STARTING);
        // the game's page "reading world data"
        mc.setScreen(null);
        return true;
    }

    private static boolean newWorld;

    private static void join(final Session s) {
        final Minecraft mc = Minecraft.getInstance();
        final SocketAddress at = s.server.getConnection().startMemoryChannel();
        final Connection c = Connection.connectToLocalServer(at);
        s.connection = c;
        Sessions.in(s, () -> {
            c.initiateServerboundPlayConnection(at.toString(), 0, new ClientHandshakePacketListenerImpl(c, mc, null, null, newWorld, Duration.ofNanos(System.nanoTime() - since), t -> {
            }, null));
            c.send(new ServerboundHelloPacket(mc.getUser().getName(), mc.getUser().getProfileId()));
        });
        stage(Stage.JOINING);
    }

    /** After the game's own tick, with the castle's values in place. */
    private static void tick() {
        final Session s = Sessions.back;
        if (s == null) return;
        try {
            switch (stage) {
                case STARTING -> {
                    if (s.server.isReady()) join(s);
                    else if (s.server.isStopped()) lost("its server ended", null);
                }
                case JOINING, JOINED, READY -> {
                    if (s.connection.isConnected()) Sessions.in(s, () -> live(s));
                    else lost("its connection ended", null);
                }
                case CLOSING -> {
                    if (ended(s)) closed(s);
                }
                case NONE -> {
                }
            }
        } catch (final RuntimeException e) {
            lost("it failed", e);
        }
    }

    /** What the game's tick does for a world, without the player's hands and without the screens. */
    private static void live(final Session s) {
        final Minecraft mc = Minecraft.getInstance();
        final ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.gameMode == null) {
            s.connection.tick();
            return;
        }
        if (stage == Stage.JOINING) {
            stage(Stage.JOINED);
            chunks = 0;
            steady = 0;
            joined = System.nanoTime();
        }
        level.tickRateManager().tick();
        mc.gameMode.tick();
        mc.gameRenderer.lightTexture().tick();
        mc.levelRenderer.tick();
        level.tickEntities();
        level.tick(() -> true);
        // the renderer does this, but it stands still while nobody looks at the world
        level.pollLightUpdates();
        level.getChunkSource().getLightEngine().runLightUpdates();
        level.animateTick(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
        mc.particleEngine.tick();
        if (stage == Stage.JOINED && landIsThere(mc)) stage(Stage.READY);
    }

    private static long joined;

    /** The game's own sign that it may show the world, and then the rest of the land in view. */
    private static boolean landIsThere(final Minecraft mc) {
        try {
            final Field f = ClientPacketListener.class.getDeclaredField("levelLoadStatusManager");
            f.setAccessible(true);
            if (!(f.get(mc.player.connection) instanceof LevelLoadStatusManager m) || !m.levelReady()) return false;
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        // Immersive Portals sends another shape than the game does, so no exact count is awaited: most of the square, and nothing new for half a second
        final int now = mc.level.getChunkSource().getLoadedChunksCount(), side = 2 * mc.options.getEffectiveRenderDistance() + 1;
        steady = now == chunks ? steady + 1 : 0;
        chunks = now;
        return now >= 0.75 * side * side && steady >= 10 && mc.levelRenderer.hasRenderedAllSections() || System.nanoTime() - joined > LONGEST_WAIT_NS;
    }

    // ---------------------------------------------------------------- closing

    /** The world ends by itself. The castle goes on. */
    static void lost(final String why, final Throwable cause) {
        if (!told) Sessions.LOG.error("Wicket: the world beside the castle is lost: {}", why, cause);
        told = true;
        close();
    }

    /** The world beside the castle is saved and closed, as after playing. It takes some ticks. */
    static void close() {
        final Session s = Sessions.back;
        if (s == null || stage == Stage.CLOSING) return;
        since = System.nanoTime();
        stage(Stage.CLOSING);
        // never through Minecraft.disconnect: that one ends the session in front
        Sessions.in(s, () -> {
            final ClientPacketListener l = Minecraft.getInstance().getConnection();
            if (s.connection != null) s.connection.disconnect(Component.translatable("multiplayer.disconnect.generic"));
            if (l != null) l.close();
        });
        halted = false;
    }

    private static boolean halted;

    /** Asked again and again. A server is told to end only once it runs: before that it waits for the game, and the game would wait for it. */
    private static boolean ended(final Session s) {
        if (!halted && s.server.isReady() && !s.server.isShutdown()) {
            halted = true;
            s.server.halt(false);
        }
        return s.server.isShutdown();
    }

    /** The same at once: the castle or the whole game is about to end, and the world must be on the disk before. */
    static void closeNow() {
        final Session s = Sessions.back;
        if (s == null) return;
        close();
        // its server hands the game tasks while it ends
        Minecraft.getInstance().managedBlock(() -> ended(s));
        closed(s);
    }

    private static void closed(final Session s) {
        Sessions.in(s, () -> {
            final Minecraft mc = Minecraft.getInstance();
            try {
                if (mc.level != null) {
                    NeoForge.EVENT_BUS.post(new LevelEvent.Unload(mc.level));
                    forgetParticles(mc);
                }
                OtherMods.forgetWorlds();
            } catch (final ReflectiveOperationException | RuntimeException e) {
                Sessions.LOG.error("Wicket: not all of the closed world could be cleaned up", e);
            }
            mc.levelRenderer.setLevel(null);
            mc.gui.getChat().clearMessages(true);
        });
        Sessions.dropBack();
        stage(Stage.NONE);
    }

    /** The game has one list of particles for both sessions. Those of a closed world would keep it in memory. */
    private static void forgetParticles(final Minecraft mc) throws ReflectiveOperationException {
        final Field of = Particle.class.getDeclaredField("level");
        of.setAccessible(true);
        final ClientLevel gone = mc.level;
        for (final String n : List.of("particles", "particlesToAdd", "trackingEmitters")) {
            final Field f = ParticleEngine.class.getDeclaredField(n);
            f.setAccessible(true);
            final Object all = f.get(mc.particleEngine);
            for (final Object q : all instanceof Map<?, ?> m ? m.values() : List.of(all)) {
                ((Queue<?>) q).removeIf(p -> {
                    try {
                        return of.get(p) == gone;
                    } catch (final IllegalAccessException e) {
                        throw new IllegalStateException(e);
                    }
                });
            }
        }
    }
}
