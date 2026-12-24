package dev.acemagex.snag.client;

import com.mojang.logging.LogUtils;
import com.sun.management.OperatingSystemMXBean;
import dev.acemagex.snag.Recorder;
import dev.acemagex.snag.Snag;
import dev.acemagex.snag.judge.Hitch;
import dev.acemagex.snag.judge.Verdict;
import dev.acemagex.snag.look.Around;
import dev.acemagex.snag.look.Lately;
import java.lang.management.ManagementFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.GameShuttingDownEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/** Snag's client half: it tells the recorder when a frame and a tick begin, and what goes on around them. */
@Mod(value = Snag.MOD_ID, dist = Dist.CLIENT)
public final class SnagClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final long JUST_ARRIVED = 10_000_000_000L;
    private static final long PAGE_EVERY = 60_000L;

    private final Lately newLand = new Lately();
    private final Lately land = new Lately();
    private final OperatingSystemMXBean computer = ManagementFactory.getOperatingSystemMXBean() instanceof OperatingSystemMXBean os ? os : null;
    private volatile double busy = -1;
    private volatile String dimension;
    private volatile long arrived;
    private Recorder recorder;
    private Pages pages;

    public SnagClient(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(FMLLoadCompleteEvent.class, e -> e.enqueueWork(this::start));
    }

    private void start() {
        final ModNames names = new ModNames(ModList.get());
        recorder = new Recorder(names, this::around, this::everySecond, SnagClient::note, e -> LOG.error("Snag stopped looking for hitches", e));
        pages = new Pages(recorder, names);
        recorder.start();
        final var bus = NeoForge.EVENT_BUS;
        // First in line: what other mods do at the start of a frame or tick belongs to it.
        bus.addListener(EventPriority.HIGHEST, RenderFrameEvent.Pre.class, e -> frame());
        bus.addListener(EventPriority.HIGHEST, ServerTickEvent.Pre.class, e -> tick(e.getServer()));
        bus.addListener(ServerStoppingEvent.class, e -> recorder.world().drop());
        bus.addListener(ServerStoppedEvent.class, e -> recorder.world().drop());
        bus.addListener(ChunkEvent.Load.class, this::landCame);
        bus.addListener(EntityJoinLevelEvent.class, this::joined);
        bus.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            dimension = null;
            pageWanted = true; // the clerk writes it: here it would hold up the picture
        });
        bus.addListener(GameShuttingDownEvent.class, e -> {
            recorder.stop();
            pages.write();
        });
        bus.addListener(RegisterClientCommandsEvent.class, e -> SnagCommand.register(e.getDispatcher(), recorder, pages));
        LOG.info("Snag watches the picture and the world for hitches");
    }

    /** One line for each hitch in debug.log, also for those the page only counts. A script can lay it beside other recordings. */
    private static void note(final long clock, final Hitch hitch, final Verdict v) {
        LOG.debug("HITCH {} at {} for {} ms: {} {} ({}% of {} looks){} stopped {} ms", hitch.late().kind(), clock, hitch.late().length() / 1_000_000L, v.why(), v.mod() == null ? "-" : v.mod(), v.shows(), v.looks(), hitch.late().around().loading() ? " loading" : "", hitch.late().stopped() < 0 ? -1 : hitch.late().stopped() / 1_000_000L);
    }

    /** While the game is paused the world doesn't move, and nobody is waiting for it. */
    private void frame() {
        recorder.picture().next();
        if (Minecraft.getInstance().isPaused()) recorder.world().drop();
    }

    /** The world's usual pace is one move every 50 ms. At another one, set by a command, there is nothing to compare with. */
    private void tick(final MinecraftServer server) {
        if (server.tickRateManager().isSprinting() || server.tickRateManager().tickrate() != 20) recorder.world().drop();
        else recorder.world().next();
    }

    private void landCame(final ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) land.add();
        else if (event.isNewChunk()) newLand.add();
    }

    private void joined(final EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() || event.getEntity() != Minecraft.getInstance().player) return;
        final String now = event.getLevel().dimension().location().toString();
        if (now.equals(dimension)) return;
        dimension = now;
        arrived = System.nanoTime();
    }

    private Around around() {
        final Minecraft game = Minecraft.getInstance();
        final Screen screen = game.screen;
        final boolean loading = game.level == null || game.player == null || game.getOverlay() != null || screen instanceof LevelLoadingScreen || screen instanceof ReceivingLevelScreen || screen instanceof ProgressScreen;
        final String here = dimension; // the world's thread asks too, while the picture's may just be leaving
        final String into = here != null && System.nanoTime() - arrived < JUST_ARRIVED ? called(here) : null;
        return new Around(loading, into, screen != null, newLand.count(), land.count(), busy);
    }

    /** "minecraft:the_nether" becomes "the nether". */
    private static String called(final String id) {
        return id.equals("minecraft:overworld") ? "the overworld" : id.substring(id.indexOf(':') + 1).replace('_', ' ');
    }

    private volatile boolean pageWanted;
    private long written = System.currentTimeMillis();
    private int known;

    private void everySecond() {
        if (computer != null) busy = computer.getCpuLoad();
        final int now = recorder.diary().count();
        if (!pageWanted && (now == known || System.currentTimeMillis() - written < PAGE_EVERY)) return;
        pageWanted = false;
        known = now;
        written = System.currentTimeMillis();
        pages.write();
    }
}
