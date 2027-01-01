package dev.acemagex.wicket.client.door;

import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import dev.acemagex.wicket.client.CastleMenu;
import dev.acemagex.wicket.door.Hooks;
import java.lang.reflect.Field;
import java.net.SocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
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
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** The world beside the castle: opened and joined step by step from the game's tick, and closed again, while the player walks about in the castle. */
public final class Beside {

    /** What a world does beside the castle. READY: its land is there and drawn. LEAVING: the player comes from it, and only its land is left. */
    enum Stage { NONE, STARTING, JOINING, JOINED, READY, LEAVING, CLOSING }

    /** The land is waited for until nothing new of it has come for so long, or five times as long in all. Then it is taken as it is. */
    private static final long LONGEST_WAIT_NS = 60_000_000_000L;

    /**
     * Whether a world that is opened in the castle opens beside it. Off: there is no way through to it yet, so worlds open as
     * they always did. The trial turns it on.
     */
    static volatile boolean open;

    private static volatile Stage stage = Stage.NONE;
    private static long since;
    private static int chunks;
    /** So many are awaited: reckoned with the world's values in the fields, since the castle may be looked at from farther away. */
    private static double wanted;
    private static int steady;
    private static boolean told;
    private static volatile boolean asleep;
    /** The folder of the save that is open beside the castle, until it is closed. */
    private static volatile Path held;

    private Beside() {
    }

    public static Stage stage() {
        return stage;
    }

    private static void stage(final Stage s) {
        stage = s;
        Sessions.LOG.info("Wicket: the world beside the castle: {}, after {} ms", s, (System.nanoTime() - since) / 1_000_000);
    }

    /**
     * Asked for once. With the switch off nothing here is ever called.
     *
     * @param inCastle whether the player walks in the castle
     * @return what the doorway asks
     */
    public static Beyond listen(final IEventBus modBus, final BooleanSupplier inCastle) {
        final Beyond beyond = Choosing.listen(inCastle);
        // also without a door: a world chosen in the castle then opens as it always did
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientTickEvent.Post.class, e -> Choosing.IT.afterTheTick());
        if (!Hooks.hold()) return beyond;
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> {
            if (Sessions.arriving != null) arrive(A_PICTURES_SHARE_NS);
            else Watch.picture();
            Choosing.IT.rush();
        });
        modBus.addListener(RegisterClientReloadListenersEvent.class, e -> e.registerReloadListener((ResourceManagerReloadListener) Sessions::reloaded));
        Watch.listen();
        // until the way is open nobody tells them these, and a world may be looked at before
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (!(e.getEntity() instanceof ServerPlayer p) || !Sessions.isBeside(p.server)) return;
            p.connection.send(new ClientboundSetHealthPacket(p.getHealth(), p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel()));
            p.connection.send(new ClientboundSetExperiencePacket(p.experienceProgress, p.totalExperience, p.experienceLevel));
        });
        return beyond;
    }

    /** There is a doorway to go through: worlds open beside the castle. */
    public static void openFromNowOn() {
        open = true;
    }

    /** Whether this is the save that is open beside the castle. Any thread may ask. */
    public static boolean holds(final Path save) {
        final Path h = held;
        return h != null && h.toAbsolutePath().normalize().equals(save.toAbsolutePath().normalize());
    }

    /** How many chunks of its land are there. */
    static int land() {
        return stage == Stage.JOINED || stage == Stage.READY ? chunks : 0;
    }

    /** How many are in view from there. */
    static double inView() {
        if (stage == Stage.JOINED || stage == Stage.READY) return wanted / MOST;
        final int side = 2 * Minecraft.getInstance().options.renderDistance().get() + 1;
        return side * side;
    }

    /** Whether it was only just made. */
    static boolean isNew() {
        return newWorld;
    }

    /** Immersive Portals sends another shape than the game does, so no exact count is awaited but most of the square. */
    private static double awaited() {
        final int side = 2 * Minecraft.getInstance().options.getEffectiveRenderDistance() + 1;
        return MOST * side * side;
    }

    private static final double MOST = 0.75;

    /** The way into the castle begins. {@code connects} ends whatever the game is in first, and that is not what stands behind the door. */
    public static void enter(final Runnable connects) {
        Sessions.goesIn = true;
        try {
            connects.run();
        } finally {
            Sessions.goesIn = false;
        }
        if (open) Sessions.enter();
    }

    /** The player comes out of a world whose land stays for a moment. */
    static void left() {
        since = System.nanoTime();
        told = true;
        stage(Stage.LEAVING);
    }

    // ---------------------------------------------------------------- opening

    /**
     * The last step of the game's own way of opening a world: every question about it has been asked and answered (a repair, a
     * backup, experimental settings), and its data is read. True: it opens beside the castle. False: as it always did, which
     * is also the answer when something here fails before its server exists.
     */
    public static boolean take(final LevelStorageSource.LevelStorageAccess access, final PackRepository packs, final WorldStem stem, final boolean created) {
        final Minecraft mc = Minecraft.getInstance();
        if (!open || Sessions.front == null || !Sessions.front.isCastle() || Sessions.inBack() || mc.level == null || mc.getConnection() == null || !Choosing.IT.mayOpen()) return false;
        // chosen on one of the game's own screens while another one stands beside the castle
        if (Sessions.back != null) closeNow();
        since = System.nanoTime();
        told = false;
        chunks = 0;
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
            // else it learns whose world it is only when the game has joined, and a world closed before that loses the mount its player sits on
            server.setUUID(mc.getUser().getProfileId());
            Sessions.in(s, () -> Sessions.useServer(server));
        } catch (final Exception e) {
            Sessions.LOG.error("Wicket: the world could not be opened beside the castle, so it opens in the game's own way", e);
            if (Sessions.back != null) Sessions.dropBack();
            return false;
        }
        Watch.begin(s);
        newWorld = created;
        held = access.getLevelDirectory().path();
        Choosing.IT.opens(access.getLevelId());
        asleep = false;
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
        Choosing.IT.tick();
        final Session s = Sessions.back;
        if (s == null) return;
        asleep = restsNow();
        try {
            switch (stage) {
                case STARTING -> {
                    if (s.server.isReady()) join(s);
                    else if (s.server.isStopped()) lost("its server ended", null);
                }
                case JOINING, JOINED, READY -> {
                    // for a moment after joining it has no line yet, and that is no end
                    if (s.connection.isConnected() || s.connection.isConnecting()) Sessions.in(s, () -> live(s));
                    else lost("its connection ended", null);
                }
                case CLOSING -> {
                    // as long as something waits, both must be there: with one session nobody asks any more whose a message is
                    if (Sessions.arriving == null && ended(s)) closed(s);
                }
                case NONE, LEAVING -> {
                }
            }
        } catch (final RuntimeException e) {
            lost("it failed", e);
        }
    }

    /** Asked by the world's own server, once a tick: whether it stands still as with the game's menu open. */
    public static boolean sleeps() {
        final Session s = Sessions.back;
        return asleep && s != null && s.server != null && Thread.currentThread() == s.server.getRunningThread();
    }

    /** From the moment its land is there the world goes on, seen or not. Only the menu stops it, as it would stop it over there. */
    private static boolean restsNow() {
        if (stage != Stage.READY) return false;
        final Screen open = Minecraft.getInstance().screen;
        // the castle's own menu doesn't stop the castle, which stands on a server
        return open instanceof CastleMenu || open != null && open.isPauseScreen();
    }

    /** What the game's tick does for a world, without the player's hands and without the screens. */
    private static void live(final Session s) {
        final Minecraft mc = Minecraft.getInstance();
        final ClientLevel level = mc.level;
        if (level == null || mc.player == null || mc.gameMode == null || asleep) {
            s.connection.tick();
            return;
        }
        if (stage == Stage.JOINING) {
            stage(Stage.JOINED);
            chunks = 0;
            wanted = awaited();
            steady = 0;
            joined = grew = System.nanoTime();
        }
        level.tickRateManager().tick();
        mc.gameMode.tick();
        mc.gameRenderer.lightTexture().tick();
        mc.levelRenderer.tick();
        level.tickEntities();
        // only now: the game takes every entity's place for its last one first, also where the entity's own tick is held back
        Watch.follow(s);
        level.tick(() -> true);
        // the renderer does this, but it stands still while nobody looks at the world
        level.pollLightUpdates();
        level.getChunkSource().getLightEngine().runLightUpdates();
        level.animateTick(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
        mc.particleEngine.tick();
        if (stage == Stage.JOINED && landIsThere(mc)) {
            stage(Stage.READY);
            s.vigil.open();
        }
    }

    private static long joined, grew;

    /** The game's own sign that it may show the world, and then the rest of the land in view. */
    private static boolean landIsThere(final Minecraft mc) {
        // nothing new for half a second
        final int now = mc.level.getChunkSource().getLoadedChunksCount();
        steady = now == chunks ? steady + 1 : 0;
        if (now > chunks) grew = System.nanoTime();
        chunks = now;
        try {
            final Field f = ClientPacketListener.class.getDeclaredField("levelLoadStatusManager");
            f.setAccessible(true);
            if (!(f.get(mc.player.connection) instanceof LevelLoadStatusManager m) || !m.levelReady()) return false;
        } catch (final ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        final long t = System.nanoTime();
        return now >= wanted && steady >= 10 && mc.levelRenderer.hasRenderedAllSections() || t - grew > LONGEST_WAIT_NS || t - joined > 5 * LONGEST_WAIT_NS;
    }

    // ---------------------------------------------------------------- the crossing

    /**
     * The player goes through. Mods hear of one session at a time, so in this order: farewell to the castle, the two change
     * places, the player's step, and then what has waited for them in the world, over as many pictures as it needs. The castle is
     * closed in the ticks after.
     */
    static void cross(final Beyond.Step step) {
        final Session world = Sessions.back;
        if (stage != Stage.READY || world == null || world.isCastle() || !world.vigil.through()) return;
        asleep = false;
        final Minecraft mc = Minecraft.getInstance();
        final long begun = System.nanoTime();
        final LocalPlayer here = mc.player;
        final int waiting = world.in.size();
        ClientHooks.firePlayerLogout(mc.gameMode, here);
        final long toldOut = System.nanoTime();
        NeoForge.EVENT_BUS.post(new LevelEvent.Unload(mc.level));
        final long toldGone = System.nanoTime();
        mc.getSoundManager().stop();
        final long silent = System.nanoTime();
        // until all that waited has been let go, what comes now queues behind it
        Sessions.arriving = world;
        Sessions.cross();
        told = true;
        since = begun;
        stage(Stage.CLOSING);
        final LocalPlayer there = mc.player;
        final Vec3 at = there.position();
        final float yaw = there.getYRot(), pitch = there.getXRot();
        try {
            step.take(here, there);
        } catch (final RuntimeException e) {
            Sessions.LOG.error("Wicket: the step through the door failed, so the player stands where they had waited", e);
            there.moveTo(at.x, at.y, at.z, yaw, pitch);
            there.setDeltaMovement(Vec3.ZERO);
        }
        // what the world wanted to show meanwhile, but not its loading screen
        final Screen waited = mc.screen;
        mc.screen = null;
        if (waited != null && !(waited instanceof ReceivingLevelScreen)) mc.setScreen(waited);
        pictures = 0;
        longest = 0;
        final long stepped = System.nanoTime();
        arrive(A_PICTURES_SHARE_NS);
        final long told = System.nanoTime();
        hangUp(Sessions.back);
        mc.updateTitle();
        Sessions.LOG.info("Wicket: the player went through the door, in {} ms: farewell {}, world {}, sounds {}, step {}, first word {}, line {}; {} things had waited for them, and {} ms have gone since a blow", ms(begun, System.nanoTime()), ms(begun, toldOut), ms(toldOut, toldGone), ms(toldGone, silent), ms(silent, stepped), ms(stepped, told), ms(told, System.nanoTime()), waiting, Watch.sinceTheBlow());
    }

    private static long ms(final long from, final long to) {
        return (to - from) / 1_000_000;
    }

    /** What has waited for the player gets this much of each picture. A single one of them may take longer. */
    private static final long A_PICTURES_SHARE_NS = 30_000_000;
    private static int pictures;
    private static long longest;

    /** Lets go what has waited, in its order. What the world says meanwhile queues behind it, and so do the answers of mods. */
    private static void arrive(final long share) {
        final Session world = Sessions.arriving;
        final long begun = System.nanoTime();
        final long[] last = {begun};
        final boolean all = world.in.letSomeGo(Runnable::run, e -> Sessions.LOG.error("Wicket: a mod failed on what had waited for the player", e), () -> {
            final long now = System.nanoTime();
            longest = Math.max(longest, now - last[0]);
            last[0] = now;
            return !world.greeted || now - begun < share;
        });
        pictures++;
        if (!all) return;
        Sessions.arriving = null;
        world.out.letGo(world.connection::send, e -> Sessions.LOG.error("Wicket: a message that had waited for the player could not be sent", e));
        Sessions.LOG.info("Wicket: all that had waited for the player is told, over {} pictures; the longest took {} ms", pictures, longest / 1_000_000);
    }

    // ---------------------------------------------------------------- closing

    /** The world ends by itself. The castle goes on. */
    static void lost(final String why, final Throwable cause) {
        if (!told || cause != null) Sessions.LOG.error("Wicket: the world beside the castle is lost: {}", why, cause);
        told = true;
        Choosing.IT.lost();
        close();
    }

    /** The one beside is closed; a world is saved, as after playing. It takes some ticks. */
    static void close() {
        final Session s = Sessions.back;
        if (s == null || stage == Stage.CLOSING) return;
        if (s.left) {
            // no server and no line: it goes at once
            closed(s);
            return;
        }
        s.vigil.shut();
        since = System.nanoTime();
        stage(Stage.CLOSING);
        hangUp(s);
        halted = false;
    }

    /** Never through {@code Minecraft.disconnect}: that one ends the session in front. Whatever fails here, its server is still waited for. */
    private static void hangUp(final Session s) {
        tidy(s, () -> {
            final LocalPlayer p = Sessions.player(s);
            if (s.connection != null) s.connection.disconnect(Component.translatable("multiplayer.disconnect.generic"));
            if (p != null) p.connection.close();
        });
    }

    private static void tidy(final Session s, final Runnable r) {
        try {
            Sessions.closing(s, r);
        } catch (final RuntimeException e) {
            Sessions.LOG.error("Wicket: not all of the closed session could be cleaned up", e);
        }
    }

    private static boolean halted;

    /** Asked again and again. A server is told to end only once it runs: before that it waits for the game, and the game would wait for it. */
    private static boolean ended(final Session s) {
        if (s.server == null) return true;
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
        // whoever is about to hear of the end has heard of the beginning
        if (Sessions.arriving != null) arrive(Long.MAX_VALUE);
        close();
        if (Sessions.back != s) return;
        // its server hands the game tasks while it ends
        Minecraft.getInstance().managedBlock(() -> ended(s));
        closed(s);
    }

    /**
     * The player is about to make a new world. Whatever was chosen is given up, and closed before this returns: the game reads all its
     * data anew for that, and a mod that draws the new world beforehand says that a server starts and ends. Mods would take that for
     * the world that waits here, and forget it.
     */
    public static void giveUpNow() {
        Choosing.IT.cancel();
        closeNow();
    }

    private static void closed(final Session s) {
        tidy(s, () -> {
            final Minecraft mc = Minecraft.getInstance();
            // the game's own field keeps the world that the player is in
            final ClientLevel gone = Sessions.level(s);
            try {
                if (gone != null) {
                    // of the castle's end mods were told at the crossing, and of a world's that was played as it ended
                    if (!s.isCastle() && !s.left) NeoForge.EVENT_BUS.post(new LevelEvent.Unload(gone));
                    forgetParticles(mc, gone);
                }
                if (s.left) OtherMods.farewell();
                OtherMods.forgetWorlds();
            } catch (final ReflectiveOperationException | RuntimeException e) {
                Sessions.LOG.error("Wicket: not all of the closed world could be cleaned up", e);
            }
            if (s.isCastle()) {
                Sessions.disposeGuests();
                return;
            }
            mc.levelRenderer.setLevel(null);
            mc.gui.getChat().clearMessages(true);
        });
        if (s.isCastle()) {
            Sessions.dropCastle();
        } else {
            Sessions.dropBack();
            Watch.end();
        }
        held = null;
        stage(Stage.NONE);
    }

    /** The game has one list of particles for both sessions. Those of a closed world would keep it in memory. */
    private static void forgetParticles(final Minecraft mc, final ClientLevel gone) throws ReflectiveOperationException {
        final Field of = Particle.class.getDeclaredField("level");
        of.setAccessible(true);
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
