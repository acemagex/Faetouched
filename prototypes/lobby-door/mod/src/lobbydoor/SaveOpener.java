package lobbydoor;

import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.serialization.Dynamic;
import java.lang.reflect.Field;
import java.net.SocketAddress;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.LevelLoadStatusManager;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ServerboundHelloPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.WorldStem;
import net.minecraft.server.level.progress.LoggerChunkProgressListener;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelDataAndDimensions;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Opens a save beside the lobby and joins it, step by step from the client's tick, and closes whichever session is in the back. */
final class SaveOpener {
    enum Stage { NONE, READING, STARTING, JOINING, JOINED, READY, CLOSING }

    static Stage stage = Stage.NONE;
    static long chosenAt, joinedAt;
    static String lost;
    private static CompletableFuture<WorldStem> stem;
    private static LevelStorageSource.LevelStorageAccess access;
    private static PackRepository packs;
    private static int closing, chunks, steady;

    private SaveOpener() {}

    static long sinceChoice() { return (System.nanoTime() - chosenAt) / 1_000_000; }
    private static void stage(Stage s) {
        stage = s;
        Out.line("stage", "stage", s, "ms", sinceChoice());
    }

    static void open(String name) throws Exception {
        Minecraft mc = Sessions.mc;
        chosenAt = System.nanoTime();
        lost = null;
        OtherMods.forgetTheLobbysSettings();
        access = mc.getLevelSource().validateAndCreateAccess(name);
        packs = ServerPacksSource.createPackRepository(access);
        Dynamic<?> tag = access.getDataTag();
        WorldLoader.InitConfig ic = new WorldLoader.InitConfig(LevelStorageSource.getPackConfig(tag, packs, false), Commands.CommandSelection.INTEGRATED, 2);
        Session s = Sessions.openBack("save");
        stem = WorldLoader.load(ic, ctx -> {
            Registry<LevelStem> stems = ctx.datapackDimensions().registryOrThrow(Registries.LEVEL_STEM);
            LevelDataAndDimensions d = LevelStorageSource.getLevelDataAndDimensions(tag, ctx.dataConfiguration(), stems, ctx.datapackWorldgen());
            return new WorldLoader.DataLoadOutput<>(d.worldData(), d.dimensions().dimensionsRegistryAccess());
        }, WorldStem::new, Util.backgroundExecutor(), mc);
        Sessions.front.connection = mc.getConnection().getConnection();
        s.ticks = 0;
        stage(Stage.READING);
    }

    private static void start(Session s) throws Exception {
        Minecraft mc = Sessions.mc;
        WorldStem w = stem.get();
        access.saveDataTag(w.registries().compositeAccess(), w.worldData());
        Field f = Minecraft.class.getDeclaredField("authenticationService");
        f.setAccessible(true);
        Services services = Services.create((YggdrasilAuthenticationService) f.get(mc), mc.gameDirectory);
        services.profileCache().setExecutor(mc);
        GameProfileCache.setUsesAuthentication(false);
        IntegratedServer server = MinecraftServer.spin(thread -> {
            IntegratedServer n = new IntegratedServer(thread, mc, access, packs, w, services, LoggerChunkProgressListener::createFromGameruleRadius);
            s.server = n;
            return n;
        });
        Sessions.in(s, () -> Sessions.useServer(server));
        stage(Stage.STARTING);
    }

    private static void connect(Session s) {
        Minecraft mc = Sessions.mc;
        SocketAddress a = s.server.getConnection().startMemoryChannel();
        Connection c = Connection.connectToLocalServer(a);
        s.connection = c;
        Sessions.in(s, () -> {
            c.initiateServerboundPlayConnection(a.toString(), 0, new ClientHandshakePacketListenerImpl(c, mc, null, null, false, null, t -> {}, null));
            c.send(new ServerboundHelloPacket(mc.getUser().getName(), mc.getUser().getProfileId()));
        });
        stage(Stage.JOINING);
    }

    /** After the client's own tick, with the front session's values in place. */
    static void tick() {
        Session s = Sessions.back;
        if (s == null) return;
        try {
            switch (stage) {
                case READING -> { if (stem.isDone()) start(s); }
                case STARTING -> { if (s.server.isReady()) connect(s); }
                case JOINING, JOINED, READY -> {
                    if (!s.connection.isConnected()) {
                        if (lost == null) Out.line("lost", "why", lost = String.valueOf(s.connection.getDisconnectionDetails()));
                        return;
                    }
                    Sessions.in(s, () -> live(s));
                }
                case CLOSING -> close(s);
                case NONE -> { }
            }
        } catch (Throwable t) {
            if (lost != null) return;
            lost = t.toString();
            Sessions.LOG.error("THE SAVE BESIDE THE LOBBY FAILED", t);
            Out.line("lost", "why", lost);
        }
    }

    /** What Minecraft.tick does for a world, without the player's hands and without the screens. */
    private static void live(Session s) {
        Minecraft mc = Sessions.mc;
        if (mc.level == null || mc.player == null || mc.gameMode == null) { s.connection.tick(); return; }
        s.ticks++;
        if (stage == Stage.JOINING) { stage(Stage.JOINED); joinedAt = System.nanoTime(); }
        mc.level.tickRateManager().tick();
        mc.gameMode.tick();
        mc.gameRenderer.lightTexture().tick();
        mc.levelRenderer.tick();
        mc.level.tickEntities();
        mc.level.tick(() -> true);
        mc.level.pollLightUpdates(); // the renderer does this, but it stands still while nobody looks at the door
        mc.level.getChunkSource().getLightEngine().runLightUpdates();
        mc.level.animateTick(mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ());
        mc.particleEngine.tick();
        if (stage == Stage.JOINED && landIsThere()) stage(Stage.READY);
    }

    /** The game's own sign that it may show the world, then the rest of the land in view, for ten seconds at most (a minute with the whole pack, whose land in view is larger). */
    private static boolean landIsThere() {
        Minecraft mc = Sessions.mc;
        try {
            Field f = ClientPacketListener.class.getDeclaredField("levelLoadStatusManager");
            f.setAccessible(true);
            if (!(f.get(mc.player.connection) instanceof LevelLoadStatusManager m) || !m.levelReady()) return false;
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
        // Immersive Portals sends another shape than the game does, so no count is awaited: most of the square, and nothing new for half a second
        int now = mc.level.getChunkSource().getLoadedChunksCount(), side = 2 * mc.options.getEffectiveRenderDistance() + 1;
        steady = now == chunks ? steady + 1 : 0;
        chunks = now;
        boolean built = mc.levelRenderer.hasRenderedAllSections(), late = System.nanoTime() - joinedAt > (LobbyDoor.pack() ? 60_000_000_000L : 10_000_000_000L);
        boolean all = now >= 0.75 * side * side && steady >= 10 && built;
        if (all || late) Out.line("land", "chunks", now, "steadyTicks", steady, "built", built, "gaveUp", !all);
        return all || late;
    }

    // ---------------------------------------------------------------- closing

    /** The session in the back ends while the one in front goes on. */
    static void closeBack() {
        closing = 0;
        chosenAt = System.nanoTime();
        stage(Stage.CLOSING);
    }

    private static void close(Session s) {
        // never through Minecraft.disconnect: that one ends the session in front
        if (closing++ == 0) {
            Sessions.in(s, () -> {
                ClientPacketListener l = Sessions.mc.getConnection();
                s.connection.disconnect(Component.literal("The door is closed"));
                if (l != null) l.close();
            });
            if (s.server != null) s.server.halt(false);
            return;
        }
        if (s.server != null && !s.server.isShutdown()) return;
        long t = System.nanoTime();
        boolean lobby = s.server == null;
        Sessions.in(s, () -> {
            // the crossing has already told the mods that the lobby is gone
            if (!lobby && Sessions.mc.level != null) NeoForge.EVENT_BUS.post(new LevelEvent.Unload(Sessions.mc.level));
            Particles.forget(Sessions.mc.level);
            Portals.forgetWorlds();
            if (lobby) Sessions.disposeGuests(); else Sessions.mc.levelRenderer.setLevel(null);
            Sessions.mc.gui.getChat().clearMessages(true);
        });
        if (lobby) Sessions.dropLobby(); else Sessions.dropBack();
        Out.line("closed", "session", s, "ms", sinceChoice(), "cleanUpMs", (System.nanoTime() - t) / 1_000_000);
        stage = Stage.NONE;
    }
}
