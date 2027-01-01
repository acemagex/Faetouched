package dev.acemagex.stint;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.UnusedUseEvent;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.RegisterStintEvent;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintRecords;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.Stints;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.command.StintCommands;
import dev.acemagex.stint.data.Readers;
import dev.acemagex.stint.data.StintData;
import dev.acemagex.stint.data.StintLoader;
import dev.acemagex.stint.net.ClientSink;
import dev.acemagex.stint.net.MarkNote;
import dev.acemagex.stint.net.Payloads;
import dev.acemagex.stint.net.Sender;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.run.Registry;
import dev.acemagex.stint.run.Sessions;
import dev.acemagex.stint.step.LiveSession;
import dev.acemagex.stint.step.Mark;
import dev.acemagex.stint.test.TestMechanic;
import dev.acemagex.stint.test.TestOpen;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import java.util.OptionalLong;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.slf4j.Logger;

/**
 * Stint's entry point. Internal: other mods use {@code dev.acemagex.stint.api} only (suite/README.md, the rules; the
 * package boundary in docs/architecture.md). Registers the session's activity kind and Stint's touch guard
 * with Heddle, posts {@link RegisterStintEvent}, reads target and sequence files on each data load, runs one engine per
 * server, sends records to their watchers, and marks a stint on Heddle's unused right-click ahead of a knack. Its client
 * half is {@code dev.acemagex.stint.client.StintClient}, a {@code @Mod} of its own for the client dist (rule 4).
 */
@Mod(Stint.MOD_ID)
public final class Stint {

    public static final String MOD_ID = "stint";
    /**
     * The test switch, beside Heddle's and Knack's: the test step type and mechanic, the test files, the test item, and
     * {@code /stint test}. Since 0.7.0 also on with Heddle's own switch (Heddle 0.14.0's {@code TestSwitch}: its property,
     * or {@code /heddle test on} and a restart, B-183), so one switch turns on Heddle's and Stint's test sides in the game (Knack, Lode and Cantrip read their own properties only); the
     * property {@code stint.test} stays for the headless rows. Read once, at construction.
     */
    public static final boolean TEST = Boolean.getBoolean("stint.test") || heddleSwitch();

    /** Heddle's switch, or off where it cannot be read (a plain test loads this class with no game and no game folder). */
    private static boolean heddleSwitch() {
        try {
            return dev.acemagex.heddle.api.TestSwitch.on();
        } catch (final RuntimeException | LinkageError ex) {
            return false;
        }
    }
    /** The note Stint's client attaches to the unused right-click (one long: {@link MarkNote}). */
    public static final ResourceLocation NOTE = ResourceLocation.fromNamespaceAndPath(MOD_ID, "mark");
    private static final Logger LOG = LogUtils.getLogger();

    private static final Registry REGISTRY = new Registry(() -> ModLoadingContext.get().getActiveNamespace());
    private static volatile StintData data = StintData.EMPTY;
    private static volatile Engine engine;
    private static volatile Sender sender;
    private static dev.acemagex.stint.replay.Recorder recorder;

    public Stint(final IEventBus modBus, final ModContainer container) {
        StintApi.install(new Services());
        // 0.7.0: the workpiece block, always; the test remains item only under the test switch
        dev.acemagex.stint.work.Workpiece.register(modBus);
        dev.acemagex.stint.step.VeinSounds.register(modBus);
        dev.acemagex.stint.work.HalfWorked.register(modBus);
        // 0.29.0: what sheets are linked on
        dev.acemagex.stint.link.LinkBoards.register(modBus);
        // 0.31.0: what a piece is set on to be traced on all sides
        dev.acemagex.stint.table.TracingTables.register(modBus);
        dev.acemagex.stint.pattern.PatternServer.register(modBus, container);
        // 0.26.0: golems, behind a switch of their own
        dev.acemagex.stint.golem.Golems.register(modBus);
        if (TEST) {
            dev.acemagex.stint.test.TestRemains.register(modBus);
            dev.acemagex.stint.test.LinkRows.register(modBus);
            Readers.stintTestFiles = true;
            modBus.addListener(net.neoforged.neoforge.event.AddPackFindersEvent.class, dev.acemagex.stint.test.TagRows::onAddPackFinders);
        }
        modBus.addListener(RegisterHeddleEvent.class, Stint::registerHeddle);
        modBus.addListener(RegisterPayloadHandlersEvent.class, Stint::registerPayloads);
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(Stint::postRegistration));
        modBus.addListener(RegisterStintEvent.class, Stint::registerOwn);
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(
                // the lookup the game reads its recipes with: as a server starts, it knows a tag before the tag is filled
                new StintLoader(() -> env(e.getServerResources().getRegistryLookup()), d -> data = d)));
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new dev.acemagex.stint.table.PieceFiles()));
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new dev.acemagex.stint.replay.PaceFiles()));
        NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, e -> start(e.getServer()));
        if (TEST) NeoForge.EVENT_BUS.addListener(ServerStartedEvent.class, dev.acemagex.stint.test.TagRows::started);
        // 0.3.1 (B-168): after a /reload the target files may name other blocks: claim the kinds again (no player: the reload's sync)
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.OnDatapackSyncEvent.class, e -> {
            final Engine en = engine;
            if (en != null && e.getPlayer() == null) {
                en.places().claimKinds();
                en.afterReload();
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> stop());
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> dev.acemagex.stint.table.TracingTables.stop());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> {
            // nothing Stint does on a tick may throw out to the server: a fault is logged and the next tick tries again
            try {
                final Engine en = engine;
                if (en != null) en.tick();
                dev.acemagex.stint.table.TracingTables.tick(e.getServer());
                final Sender s = sender;
                if (s != null) s.flush();
                if (TEST) {
                    dev.acemagex.stint.test.CarveRows.tick(e.getServer().overworld());
                    dev.acemagex.stint.test.LiveRows.tick();
                }
            } catch (final RuntimeException ex) {
                LOG.error("Stint: a tick failed: {}", ex.toString(), ex);
            }
            ACTS.refill();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, UnusedUseEvent.class, Stint::onUnusedUse);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, dev.acemagex.stint.work.HalfWorked::onRightClick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, dev.acemagex.stint.link.LinkBoards::onRightClick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, dev.acemagex.stint.table.TracingTables::onRightClick);
        NeoForge.EVENT_BUS.addListener(ChunkWatchEvent.Sent.class, e -> {
            final Sender s = sender;
            if (s != null) s.chunkSent(e.getPlayer(), e.getLevel(), e.getPos());
        });
        NeoForge.EVENT_BUS.addListener(ChunkWatchEvent.UnWatch.class, e -> {
            final Sender s = sender;
            if (s != null) s.chunkUnwatched(e.getPlayer(), e.getLevel(), e.getPos());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, e -> {
            final Sender s = sender;
            if (s != null && e.getEntity() instanceof ServerPlayer p) s.startTracking(p, e.getTarget());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StopTracking.class, e -> {
            final Sender s = sender;
            if (s != null && e.getEntity() instanceof ServerPlayer p) s.stopTracking(p, e.getTarget());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            final Sender s = sender;
            if (s != null && e.getEntity() instanceof ServerPlayer p) s.forgetPlayer(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            final Sender s = sender;
            if (s != null && e.getEntity() instanceof ServerPlayer p) s.moved(p);
        });
        // a chunk loading may come from a worker thread: the engine only notes it, and acts at the next tick
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Load.class, e -> {
            final Engine en = engine;
            if (en != null && e.getLevel() instanceof ServerLevel level) en.server().execute(() -> en.chunkLoaded(level, e.getChunk().getPos()));
        });
        NeoForge.EVENT_BUS.addListener(EntityLeaveLevelEvent.class, Stint::onEntityLeave);
        // entities load after their chunk: an entity record's passed deadlines are checked when its entity joins
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> {
            final Engine en = engine;
            if (en != null && e.getLevel() instanceof ServerLevel) en.server().execute(() -> en.entityJoined(e.getEntity()));
        });
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, e -> {
            final Engine en = engine;
            if (en != null && e.getLevel() instanceof ServerLevel level) en.chunkUnloaded(level, e.getChunk().getPos());
        });
        // 0.25.0: the recorder hears a stint begin and end before anybody who may take its target away
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, dev.acemagex.stint.api.StintBegunEvent.class, e -> {
            if (recorder != null) recorder.begun(e);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, dev.acemagex.stint.api.StintEndedEvent.class, e -> {
            if (recorder != null) recorder.ended(e);
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> StintCommands.register(e.getDispatcher(), Stint::engine));
        if (TEST) LOG.warn("Stint: the test switch is on (-Dstint.test=true or Heddle's): the test step type, live mechanic, files and item, and /stint test");
        LOG.info("Stint {} loaded", container.getModInfo().getVersion());
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** The running server's engine, or null between servers. */
    public static Engine engine() {
        return engine;
    }

    public static StintData data() {
        return data;
    }

    public static Registry registry() {
        return REGISTRY;
    }

    private static Readers.Env env(final HolderLookup.Provider registries) {
        return new Readers.Env(HeddleApi.rules(registries), REGISTRY::type, (json, keys, rules) -> HeddleApi.targets().read(json, keys, rules),
                id -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != net.minecraft.world.item.Items.AIR).isPresent());
    }

    private static void registerOwn(final RegisterStintEvent e) {
        e.stepType(Mark.ID, Mark.INSTANCE);
        e.stepType(LiveSession.ID, new LiveSession(REGISTRY::mechanic, new LiveHost()));
        // 0.2.0: the vein's mechanics
        e.stepType(dev.acemagex.stint.step.SetProps.ID, new dev.acemagex.stint.step.SetProps());
        e.stepType(dev.acemagex.stint.step.BeatStep.ID, new dev.acemagex.stint.step.BeatStep());
        e.stepType(dev.acemagex.stint.step.Drive.ID, new dev.acemagex.stint.step.Drive());
        // 0.3.0: the memory step
        e.stepType(dev.acemagex.stint.step.RecallStep.ID, new dev.acemagex.stint.step.RecallStep());
        // 0.7.0: carving and tracing
        e.stepType(dev.acemagex.stint.step.CarveStep.ID, new dev.acemagex.stint.step.CarveStep());
        e.stepType(dev.acemagex.stint.step.TraceStep.ID, new dev.acemagex.stint.step.TraceStep(REGISTRY::path));
        e.tracePath(dev.acemagex.stint.step.PointsSource.ID, dev.acemagex.stint.step.PointsSource.INSTANCE);
        // 0.31.0: on the side of a piece that is turned to its worker
        e.tracePath(dev.acemagex.stint.table.SideSource.ID, new dev.acemagex.stint.table.SideSource());
        // 0.8.0: the veins' new order: a web over the whole vein to trace, and the spikes struck in by hand
        e.tracePath(dev.acemagex.stint.step.WebSource.ID, dev.acemagex.stint.step.WebSource.INSTANCE);
        e.stepType(dev.acemagex.stint.step.HammerStep.ID, new dev.acemagex.stint.step.HammerStep());
        // 0.18.0: one hidden flaw found by ear, and one blow
        e.stepType(dev.acemagex.stint.step.SoundStep.ID, new dev.acemagex.stint.step.SoundStep());
        // 0.11.0: a line cut by clicks
        e.stepType(dev.acemagex.stint.step.ChiselStep.ID, new dev.acemagex.stint.step.ChiselStep(REGISTRY::path));
        // 0.29.0: links that take in a set order
        e.stepType(dev.acemagex.stint.link.LinkStep.ID, new dev.acemagex.stint.link.LinkStep());
        if (TEST) {
            e.stepType(TestOpen.ID, TestOpen.INSTANCE);
            e.tracePath(dev.acemagex.stint.test.TestKept.ID, new dev.acemagex.stint.test.TestKept());
            e.liveMechanic(TestMechanic.ID, TestMechanic.INSTANCE);
            e.liveMechanic(dev.acemagex.stint.test.TestLive.ID, dev.acemagex.stint.test.TestLive.INSTANCE);
        }
    }

    private static void postRegistration() {
        ModLoader.postEventWrapContainerInModOrder(new RegisterStintEvent(REGISTRY));
        REGISTRY.fix();
        LOG.info("Stint: {} step type(s) registered: {}", REGISTRY.types().size(), REGISTRY.types().keySet());
    }

    private static void registerHeddle(final RegisterHeddleEvent e) {
        e.activityKind(Sessions.KIND, Sessions.rules(), Sessions.listener(Stint::engine));
        e.activityKind(Sessions.LIVE, Sessions.liveRules(), Sessions.listener(Stint::engine));
        e.touchGuard(Sessions.GUARD, q -> {
            final Engine en = engine;
            return en == null ? dev.acemagex.heddle.api.Verdict.yes() : en.sessions().guard(q);
        });
        // 0.2.0: the beat's timed input and set_props' picks
        e.timedInput(dev.acemagex.stint.step.BeatStep.KIND, new dev.acemagex.stint.step.BeatInputs());
        e.pickHandler(dev.acemagex.stint.step.SetPropsPicks.SCENE, new dev.acemagex.stint.step.SetPropsPicks());
        e.pickHandler(dev.acemagex.stint.step.RecallPicks.SCENE, new dev.acemagex.stint.step.RecallPicks());
        // 0.7.0: carving's held chips
        e.pickHandler(dev.acemagex.stint.step.CarvePicks.SCENE, CARVE_PICKS);
        e.pickHandler(dev.acemagex.stint.step.TracePicks.SCENE, new dev.acemagex.stint.step.TracePicks());
        e.pickHandler(dev.acemagex.stint.step.HammerPicks.SCENE, new dev.acemagex.stint.step.HammerPicks());
        e.pickHandler(dev.acemagex.stint.step.ChiselPicks.SCENE, new dev.acemagex.stint.step.ChiselPicks());
        e.pickHandler(dev.acemagex.stint.step.SoundPicks.SCENE, new dev.acemagex.stint.step.SoundPicks());
        e.pickHandler(dev.acemagex.stint.link.LinkPicks.SCENE, new dev.acemagex.stint.link.LinkPicks());
        e.pickHandler(dev.acemagex.stint.table.TablePicks.SCENE, new dev.acemagex.stint.table.TablePicks());
        // the remains row's outcome, under the test switch only
        if (TEST) e.outcome(dev.acemagex.stint.test.TestDouble.ID, new dev.acemagex.stint.test.TestDouble());
        if (TEST) e.outcome(dev.acemagex.stint.test.TestScore.ID, new dev.acemagex.stint.test.TestScore());
        if (TEST) e.outcome(dev.acemagex.stint.test.TestName.ID, new dev.acemagex.stint.test.TestName());
    }

    /** Carving's pick handler (the rows hand it samples under the test switch). */
    public static final dev.acemagex.stint.step.CarvePicks CARVE_PICKS = new dev.acemagex.stint.step.CarvePicks();

    private static void start(final MinecraftServer server) {
        final Engine en = new Engine(server, Stint::data, REGISTRY, NeoForge.EVENT_BUS::post);
        final Sender s = new Sender(en);
        en.listener(s);
        sender = s;
        engine = en;
        recorder = new dev.acemagex.stint.replay.Recorder(en);
        en.notice(recorder);
        LOG.info("Stint: {} record(s) in the world", en.file().size());
    }

    /**
     * Test only ({@code /stint test restart}): as after a restart, in one server: the record file is saved, read back
     * through its own load into a fresh instance that replaces it in the storage, and a new engine and sender are made
     * on it (sessions' holders, watches, the deadline queue and the senders' counts start empty, as after a restart).
     * Returns the records read back.
     */
    public static int restartForTest() {
        final Engine old = engine;
        if (old == null) return -1;
        final MinecraftServer server = old.server();
        final net.minecraft.nbt.CompoundTag saved = old.file().save(new net.minecraft.nbt.CompoundTag(), server.registryAccess());
        old.lives().stopAll();
        old.file().beforeSave(null);
        old.zones().stopAll();
        old.places().stopAll();
        final dev.acemagex.stint.record.RecordFile fresh = dev.acemagex.stint.record.RecordFile.load(saved, server.registryAccess());
        server.overworld().getDataStorage().set(dev.acemagex.stint.record.RecordFile.NAME, fresh);
        fresh.setDirty();
        start(server);
        return fresh.size();
    }

    /** Test only ({@code /stint test reload}): Stint's part of a /reload, its data read again from the server's resources. Returns the target files loaded. */
    public static int reloadForTest() {
        final Engine en = engine;
        if (en == null) return -1;
        final MinecraftServer server = en.server();
        new StintLoader(() -> env(server.registryAccess()), d -> data = d).loadNow(server.getResourceManager());
        en.places().claimKinds();
        en.afterReload();
        return data.targets().size();
    }

    /** Test only: one sequence replaced in the loaded data, as a reload of a changed file would; nothing without the test switch. */
    public static void sequenceForTest(final dev.acemagex.stint.data.Defs.SequenceFile sequence) {
        if (TEST) data = data.with(sequence);
    }

    /** Test only: no data file loads, as when a pack's are broken at a start; {@link #reloadForTest} reads them again. */
    public static void noDataForTest() {
        if (TEST) data = StintData.EMPTY;
    }

    private static void stop() {
        ACTS.clear();
        final Engine en = engine;
        if (en != null) {
            // 0.14.0: what was broken in the last tick, so that no record is saved whose inputs went with its piece
            en.recheckAll();
            // 0.9.0: the server saves after this event, with no engine left to ask: live states go into their records now
            en.lives().stopAll();
            en.file().beforeSave(null);
            en.zones().stopAll();
            en.places().stopAll();
        }
        engine = null;
        sender = null;
        recorder = null;
    }

    /** The running server's recorder, for the rows; null between servers. */
    public static dev.acemagex.stint.replay.Recorder recorder() {
        return recorder;
    }

    // ---- the mark -------------------------------------------------------------------------------------------------

    /**
     * What an unused right-click touched: a block hit or an entity hit. A miss (an air click, handed on by Heddle as a
     * {@code BlockHitResult.miss} at the end of the pick ray, its position the block there) touches nothing (0.3.1, B-168).
     */
    static Optional<Touched> touched(final net.minecraft.world.phys.HitResult hit) {
        if (hit instanceof BlockHitResult b) {
            return b.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? Optional.empty()
                    : Optional.of(new Touched.Block(b.getBlockPos(), b.getDirection(), b.getLocation()));
        }
        if (hit instanceof EntityHitResult eh) return Optional.of(new Touched.OfEntity(eh.getEntity()));
        return Optional.empty();
    }

    /** Heddle's unused right-click, ahead of a knack (HIGH; suite rule in play 2): a touch on a block or an entity. */
    private static void onUnusedUse(final UnusedUseEvent e) {
        final Engine en = engine;
        if (en == null || e.isHandled()) return;
        final ServerPlayer p = e.getPlayer();
        final Optional<Touched> t = touched(e.getHit());
        if (t.isEmpty()) return;
        final Touched touched = t.get();
        final OptionalLong note = e.note(NOTE);
        if (TEST) TEST_NOTES.put(p.getScoreboardName(), note.isPresent() ? Long.toString(note.getAsLong()) : "none");
        final StintStart s = en.touch(p, touched);
        if (note.isPresent()) {
            final long server = MarkNote.of(switch (s) {
                case StintStart.Begun b -> Optional.empty();
                case StintStart.Resumed r -> Optional.of(r.record().identity());
                default -> Optional.empty();
            });
            if (note.getAsLong() != server && LOG.isDebugEnabled()) LOG.debug("Stint: {}'s client saw another record at the mark ({} against {})", p.getScoreboardName(), note.getAsLong(), server);
        }
        switch (s) {
            case StintStart.NotThis n -> { }
            case StintStart.Refused r -> {
                e.setHandled();
                p.displayClientMessage(r.reason(), true);
                if (TEST) LOG.info("Stint: {}'s mark refused: {}", p.getScoreboardName(), r.reason().getString());
            }
            default -> e.setHandled();
        }
    }

    private static void onEntityLeave(final EntityLeaveLevelEvent e) {
        final Engine en = engine;
        if (en == null || e.getLevel().isClientSide()) return;
        final Entity ent = e.getEntity();
        final Entity.RemovalReason why = ent.getRemovalReason();
        if (why == null || !why.shouldDestroy()) return;
        en.file().of(ent.getUUID()).ifPresent(r -> en.server().execute(() -> en.end(r, StintEndReason.TARGET_GONE, Optional.empty(), Optional.empty())));
    }

    // ---- payloads -------------------------------------------------------------------------------------------------

    private static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        final var reg = event.registrar(Payloads.VERSION);
        reg.playToClient(Payloads.SummaryBatch.TYPE, Payloads.SummaryBatch.CODEC, (p, c) -> sink(s -> s.summaries(p)));
        reg.playToClient(Payloads.Forget.TYPE, Payloads.Forget.CODEC, (p, c) -> sink(s -> s.forget(p)));
        reg.playToClient(Payloads.Holders.TYPE, Payloads.Holders.CODEC, (p, c) -> sink(s -> s.holders(p)));
        reg.playToClient(Payloads.Choreography.TYPE, Payloads.Choreography.CODEC, (p, c) -> sink(s -> s.choreography(p)));
        reg.playToClient(Payloads.Live.TYPE, Payloads.Live.CODEC, (p, c) -> sink(s -> s.live(p)));
        reg.playToClient(Payloads.Linked.TYPE, Payloads.Linked.CODEC, (p, c) -> sink(s -> s.linked(p)));
        reg.playToClient(Payloads.Format.TYPE, Payloads.Format.CODEC, (p, c) -> { });
        reg.playToServer(Payloads.Act.TYPE, Payloads.Act.CODEC, Stint::onAct);
        reg.playToServer(Payloads.TableTurn.TYPE, Payloads.TableTurn.CODEC, (p, c) -> {
            if (c.player() instanceof ServerPlayer player) dev.acemagex.stint.table.TracingTables.turn(player, p.pos(), p.to());
        });
    }

    /** Test only: the last stint:mark note the server received from each player, by name ("none" when the report had none). */
    private static final java.util.Map<String, String> TEST_NOTES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Test only (module V): the running sender, for a stand-in to watch a record; null without the test switch or between servers. */
    public static dev.acemagex.stint.net.Sender senderForTest() {
        return TEST ? sender : null;
    }

    /** Test only (the test world's mark rows): the last stint:mark note from this player, or null; always null without the test switch. */
    public static String noteForTest(final String playerName) {
        return TEST ? TEST_NOTES.get(playerName) : null;
    }

    /** Under the test switch, the last message a step refused a player's act with (0.4.0: a step's refusal is only a message). */
    private static final java.util.Map<String, String> TEST_REFUSALS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Test only: notes a step's refusal of a player's act (called by the engine's context; nothing without the switch). */
    public static void refusedForTest(final String playerName, final String message) {
        if (TEST) TEST_REFUSALS.put(playerName, message);
    }

    /** Test only: the last refusal a player was sent and forgets it, or "none". */
    public static String takeRefusalForTest(final String playerName) {
        if (!TEST) return null;
        final String r = TEST_REFUSALS.remove(playerName);
        return r == null ? "none" : r;
    }

    /** 0.9.0: what each player may send through {@code stint:act}; an act past it is dropped. */
    private static final dev.acemagex.stint.net.ActBuckets ACTS = new dev.acemagex.stint.net.ActBuckets();


    private static void sink(final java.util.function.Consumer<ClientSink> what) {
        final ClientSink s = ClientSink.Holder.sink;
        if (s != null) what.accept(s);
    }

    private static void onAct(final Payloads.Act p, final IPayloadContext c) {
        if (c.player() instanceof ServerPlayer player) receiveAct(p, player, c.listener().getConnectionType());
    }

    /** An act payload as the server takes it from a player's client (the rows hand it what a client would send). */
    public static void receiveAct(final Payloads.Act p, final ServerPlayer player, final net.neoforged.neoforge.network.connection.ConnectionType connection) {
        final Engine en = engine;
        if (en == null) return;
        if (!ACTS.take(player.getUUID())) {
            final long n = ACTS.say(player.getUUID(), en.now());
            if (n > 0) LOG.warn("Stint: {} sends acts faster than they are taken: {} not taken", player.getScoreboardName(), n);
            return;
        }
        en.file().get(p.identity()).ifPresent(r -> {
            final Optional<dev.acemagex.stint.data.Defs.StepDef> def = step(en, r, p.step());
            if (def.isEmpty()) return;
            @SuppressWarnings("unchecked")
            final StepType<Object, ?, ?> type = (StepType<Object, ?, ?>) def.get().type();
            final Object settings = def.get().settings();
            // a step whose acts are the server's alone (a beat's hits) never takes one from a client: refused before reading it
            if (!type.clientActs(settings)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stint.act.server_only", p.step()), true);
                return;
            }
            final Object act;
            final RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(p.bytes()), en.server().registryAccess(), connection);
            try {
                act = type.acts(settings).decode(buf);
                if (buf.isReadable()) throw new IllegalArgumentException(buf.readableBytes() + " byte(s) left over");
            } catch (final RuntimeException ex) {
                final long n = ACTS.say(player.getUUID(), en.now());
                if (n > 0) LOG.warn("Stint: an act from {} on step {} could not be read: {} ({} not taken)", player.getScoreboardName(), p.step(), ex.toString(), n);
                return;
            } finally {
                buf.release();
            }
            final var result = en.act(player, p.identity(), p.step(), act, ActSource.CLIENT, true);
            if (result instanceof dev.acemagex.stint.api.ActResult.Refused refused) player.displayClientMessage(refused.reason(), true);
        });
    }

    private static Optional<dev.acemagex.stint.data.Defs.StepDef> step(final Engine en, final Rec r, final String step) {
        if (r.sequence == null) return Optional.empty();
        return en.data().sequence(r.sequence).flatMap(seq -> {
            final int i = seq.index(step);
            return i < 0 ? Optional.empty() : Optional.of(seq.steps().get(i));
        });
    }

    // ---- the api's services ---------------------------------------------------------------------------------------

    private static final class Services implements StintApi.Services {
        @Override
        public Stints stints() {
            final Engine en = engine;
            if (en == null) throw new IllegalStateException("Stint: no server is running");
            return en;
        }

        @Override
        public StintRecords records(final MinecraftServer server) {
            final Engine en = engine;
            if (en == null || en.server() != server) throw new IllegalStateException("Stint: that server is not running");
            return en;
        }

        @Override
        public dev.acemagex.stint.api.Workpieces workpieces() {
            return dev.acemagex.stint.work.WorkpiecesImpl.INSTANCE;
        }

        @Override
        public dev.acemagex.stint.api.Recordings recordings() {
            return dev.acemagex.stint.replay.RecordingsImpl.INSTANCE;
        }
    }

    /** The step type's way to the running engine's live sessions (the type is registered once, an engine made per server). */
    private static final class LiveHost implements LiveSession.Host {
        @Override
        public void begin(final dev.acemagex.stint.api.StepContext<LiveSession.Settings, net.minecraft.util.Unit> ctx) {
            final Engine en = engine;
            if (en != null) en.lives().begin(ctx);
        }

        @Override
        public void act(final dev.acemagex.stint.api.StepAct<LiveSession.Settings, net.minecraft.util.Unit, Object> act) {
            final Engine en = engine;
            if (en != null) en.lives().act(act);
        }

        @Override
        public void deadline(final dev.acemagex.stint.api.StepContext<LiveSession.Settings, net.minecraft.util.Unit> ctx) {
            final Engine en = engine;
            if (en != null) en.lives().deadline(ctx);
        }

        @Override
        public void left(final dev.acemagex.stint.api.StepContext<LiveSession.Settings, net.minecraft.util.Unit> ctx) {
            final Engine en = engine;
            if (en != null) en.lives().left(ctx);
        }
    }
}
