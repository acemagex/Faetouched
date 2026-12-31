package dev.acemagex.heddle;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.ConditionType;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Medium;
import dev.acemagex.heddle.api.MediumEngine;
import dev.acemagex.heddle.api.Merger;
import dev.acemagex.heddle.api.Mergers;
import dev.acemagex.heddle.api.OutcomeType;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.RuleTypes;
import dev.acemagex.heddle.api.SyncChannel;
import dev.acemagex.heddle.api.ToolRules;
import dev.acemagex.heddle.api.PlayerActions;
import dev.acemagex.heddle.api.TouchGuard;
import dev.acemagex.heddle.action.PlayerActionsImpl;
import dev.acemagex.heddle.activity.ActivitiesImpl;
import dev.acemagex.heddle.input.InputSettings;
import dev.acemagex.heddle.input.UnusedUsePayload;
import dev.acemagex.heddle.input.UnusedUseService;
import dev.acemagex.heddle.api.Activities;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.ActivityRules;
import dev.acemagex.heddle.api.TimedInputHandler;
import dev.acemagex.heddle.api.TimedInputs;
import dev.acemagex.heddle.timed.TestTimedCommand;
import dev.acemagex.heddle.timed.TestTimedHandler;
import dev.acemagex.heddle.timed.TimedClientBridge;
import dev.acemagex.heddle.timed.TimedInputsImpl;
import dev.acemagex.heddle.timed.TimedPayloads;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import dev.acemagex.heddle.tool.ToolRulesImpl;
import dev.acemagex.heddle.client.HeddleClient;
import dev.acemagex.heddle.command.HeddleCommands;
import dev.acemagex.heddle.medium.MediumService;
import dev.acemagex.heddle.merge.MergersImpl;
import dev.acemagex.heddle.script.ScriptHost;
import dev.acemagex.heddle.rule.Builtins;
import dev.acemagex.heddle.rule.Reader;
import dev.acemagex.heddle.rule.RuleKind;
import dev.acemagex.heddle.rule.TypeLookup;
import dev.acemagex.heddle.vanilla.HeddleLoot;
import dev.acemagex.heddle.vanilla.PredicateRules;
import dev.acemagex.heddle.sync.SyncService;
import java.util.function.Function;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

/**
 * Heddle's entry point. Internal: other mods use {@code dev.acemagex.heddle.api} only (suite/README.md, the rules).
 * Makes the lookup, the mergers and sync, installs them behind {@link HeddleApi}, posts {@link RegisterHeddleEvent}
 * during common setup, and registers the commands and the sync payload.
 */
@Mod(Heddle.MOD_ID)
public final class Heddle {

    public static final String MOD_ID = "heddle";
    /**
     * The version every Heddle payload registers under: "5" since 0.11.0, whose {@code Anchor} can carry a free point (type
     * byte 3) inside any payload, Heddle's or a mod's own, which a 0.10.0 peer cannot read, so a 0.10.0 peer is turned away
     * at login, before anything is sent; every 0.10.0 payload keeps its layout (knowledge/archive/suite-api-sketches/heddle/api-sketch-0.11.md,
     * section 9). "4" from 0.10.0, which added {@code heddle:pick},
     * {@code heddle:effect} and {@code heddle:test_scene} (suite/heddle/docs/scenes-picking-and-effects.md); "3" from 0.9.0, when the unused
     * right-click's notes became one {@code long} each in the same payload {@code heddle:unused_use}; "2" from 0.7.0. A 0.6 side already fails a 0.7
     * one at login on the payloads it lacks (NeoForge's NetworkComponentNegotiator refuses missing required channels before it compares
     * versions); the bump marks the change for later versions that keep the same payload IDs but change what they carry.
     */
    // "6" from 0.13.0: a scene's drawings and pick shapes gained cases, and a pick sample its chips (suite/heddle/docs/scenes-cell-bodies.md)
    // "7" from 0.16.0: a scene's pick shapes gained a case, a set of block faces (type byte 3, B-187); a pick report is unchanged
    // "8" from 0.19.0: a decal, a ribbon and a mark each end with their blend (B-219)
    // "9" from 0.20.0: a mark ends with its grain (B-223)
    // "10" from 0.25.0: a scene may hold a text; "11" from 0.26.0: an effect call ends with its second colour
    // "12" from 0.34.0: a scene's pick shapes gained a case, a bent sheet (type byte 4)
    // "13" from 0.35.0: a scene may hold a weave
    public static final String NETWORK_VERSION = "13";
    private static final Logger LOG = LogUtils.getLogger();

    private final TypeLookup lookup = new TypeLookup();
    private final MergersImpl mergers = new MergersImpl();
    private final SyncService sync = new SyncService();
    private final MediumService medium = new MediumService();
    private final ToolRulesImpl tools = new ToolRulesImpl();
    private final PlayerActionsImpl actions = new PlayerActionsImpl(tools);
    /** 0.9.0 (H1): kinds of target (suite/heddle/docs/targets.md). */
    private final dev.acemagex.heddle.target.TargetsImpl targets = new dev.acemagex.heddle.target.TargetsImpl();
    /** 0.9.0 (H4): a describer per data component type (suite/heddle/docs/describers.md). */
    private final dev.acemagex.heddle.describe.DescribersImpl describers = new dev.acemagex.heddle.describe.DescribersImpl();
    /** 0.9.0 (H2, the author's rule of 2026-12-11): watching a held zone, noticing a change rather than refusing it. */
    private final dev.acemagex.heddle.zone.ZoneWatchesImpl zoneWatches = new dev.acemagex.heddle.zone.ZoneWatchesImpl();
    /** 0.10.0 (H5): what picks in a mod's scenes mean, and the server's checks on them (suite/heddle/docs/scenes-picking-and-effects.md). */
    private final dev.acemagex.heddle.scene.PickService picks = new dev.acemagex.heddle.scene.PickService();
    /** 0.10.0 (H7): the effect slot's sending. */
    private final dev.acemagex.heddle.scene.EffectService effects = new dev.acemagex.heddle.scene.EffectService();
    /** 0.11.0: claims on places for a player's input, both sides (suite/heddle/docs/claims.md). */
    private final dev.acemagex.heddle.claim.InputClaimsImpl inputClaims = new dev.acemagex.heddle.claim.InputClaimsImpl();
    /** 0.11.0: what a living entity wears, with the Curios hook when Curios is present (suite/heddle/docs/zone-watches-and-input.md). */
    private final dev.acemagex.heddle.worn.WornService worn = dev.acemagex.heddle.worn.WornService.load(net.neoforged.fml.ModList.get()::isLoaded);
    /** 0.22.0: places kept loaded while something runs in them, within the server's caps (suite/heddle/docs/chunk-holds.md). */
    private final dev.acemagex.heddle.hold.ChunkHoldsImpl chunkHolds = new dev.acemagex.heddle.hold.ChunkHoldsImpl(ServerConfig::holdsPerPlayer, ServerConfig::holdsPerServer,
            ServerConfig::holdMargin);
    /** The chunk holds' server rows, used only with the test switch on. */
    private final dev.acemagex.heddle.hold.HoldRows holdRows = new dev.acemagex.heddle.hold.HoldRows(chunkHolds, ServerConfig::holdsPerPlayer);
    /** 0.24.0: what a stack is put together from (suite/heddle/docs/stack-parts.md). */
    private final dev.acemagex.heddle.parts.StackPartsImpl parts = new dev.acemagex.heddle.parts.StackPartsImpl();
    /** 0.23.0: the two clocks' server row, used only with the test switch on. */
    private final dev.acemagex.heddle.clock.ClockRows clockRows = new dev.acemagex.heddle.clock.ClockRows();
    /** 0.25.0: the server row of a stroke held across a change of dimension, used only with the test switch on. */
    private final dev.acemagex.heddle.scene.StrokeRows strokeRows = new dev.acemagex.heddle.scene.StrokeRows(picks);
    /** Heddle's own attachment types (0.7.0): the running set of activities and the player's clock. */
    private final DeferredRegister<AttachmentType<?>> attachments = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    private final ActivitiesImpl activities = new ActivitiesImpl(attachments, ServerConfig::allowFakePlayers);
    private final UnusedUseService useService = new UnusedUseService(ServerConfig::inputSettings, ServerConfig::unusedUsePerSecond, ServerConfig::testRun);
    private final TimedInputsImpl timed = new TimedInputsImpl(activities, ServerConfig::timedBurst, ServerConfig::timedSlack, ServerConfig::timedGraceTicks,
            ServerConfig::allowFakePlayers);
    /** The reader for the running server's registries, made again when they change. */
    private volatile Reader serverReader;

    public Heddle(final IEventBus modBus, final ModContainer container) {
        Builtins.register(lookup);
        // 0.7.0: a tool's rules, asked of the stack (suite/heddle/docs/actions-and-guards.md)
        lookup.registerJava(RuleKind.CONDITION, Builtins.id("tool_can"), tools.toolCan());
        // 0.5.0: the bridge to vanilla's predicates and loot tables (the only vanilla registry entries Heddle makes)
        PredicateRules.register(lookup);
        HeddleLoot.init(modBus, lookup);
        // 0.9.0 (H1): Heddle's own kinds of target
        dev.acemagex.heddle.target.Kinds.register(targets);
        HeddleApi.install(new Services());
        // a PlayerData for the test world's H17 (Heddle.playerData from a script), only with the test switch on (-Dheddle.test=true or /heddle test on)
        if (ServerConfig.testRun()) dev.acemagex.heddle.script.TestPlayerData.register(attachments);
        // 0.13.0: the walkable carved test block, only with the test switch on (-Dheddle.test=true or /heddle test on) (suite/heddle/docs/testing.md)
        if (ServerConfig.testRun()) dev.acemagex.heddle.scene.TestWorkpiece.register(modBus);
        attachments.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, ServerConfig.FILE);
        modBus.addListener(ModConfigEvent.Loading.class, e -> {
            if (e.getConfig().getSpec() == ServerConfig.SPEC) ServerConfig.refresh();
        });
        modBus.addListener(ModConfigEvent.Reloading.class, e -> {
            if (e.getConfig().getSpec() != ServerConfig.SPEC) return;
            ServerConfig.refresh();
            useService.pushSettings();                     // the unused right-click's switches reach clients at once
        });
        listenForActivities();
        // What a script binding (the KubeJS plugin, when KubeJS is loaded) hands its loads to. A script's types and
        // engine may not use Minecraft's namespace or a loaded mod's ID.
        ScriptHost.init(lookup, medium, ns -> "minecraft".equals(ns) || ModList.get().isLoaded(ns));
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(this::postRegistration));
        modBus.addListener(RegisterPayloadHandlersEvent.class, sync::registerPayload);
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, sync::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            ScriptHost.clear();
            timed.onServerStopped();
            activities.onServerStopped();
        });
        // 0.7.0: a collecting break takes its drops after every loot-changing mod has spoken (suite/heddle/docs/actions-and-guards.md)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockDropsEvent.class, actions::onDrops);
        // 0.9.0 (H2): the touch guards asked from the game's own events (suite/heddle/docs/actions-and-guards.md)
        final dev.acemagex.heddle.action.GameGuards gameGuards = new dev.acemagex.heddle.action.GameGuards(actions);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, net.neoforged.neoforge.event.level.BlockEvent.BreakEvent.class, gameGuards::onBreak);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ExplosionEvent.Detonate.class, gameGuards::onDetonate);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, false, net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent.class, gameGuards::onPlace);
        // the held zone's watch: the causes noted before a change, the change found at once or by a later check
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, net.neoforged.neoforge.event.level.BlockEvent.BreakEvent.class, zoneWatches::onBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent.class, zoneWatches::onPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.neoforged.neoforge.event.level.ExplosionEvent.Detonate.class, zoneWatches::onDetonate);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, net.neoforged.neoforge.event.level.PistonEvent.Pre.class, zoneWatches::onPiston);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.neoforged.neoforge.event.level.BlockEvent.FluidPlaceBlockEvent.class, zoneWatches::onFluidPlace);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.neoforged.neoforge.event.entity.EntityMobGriefingEvent.class, zoneWatches::onMobGriefing);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.neoforged.neoforge.event.level.block.CropGrowEvent.Pre.class, zoneWatches::onCropGrow);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, net.neoforged.neoforge.event.level.BlockEvent.NeighborNotifyEvent.class, zoneWatches::onNeighborNotify);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> zoneWatches.onServerTick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> zoneWatches.onServerStopped());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l) zoneWatches.onLevelUnload(l);
        });
        // last: the game ignores this event's cancel and places whatever new state it ends with
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, net.neoforged.neoforge.event.level.BlockEvent.FluidPlaceBlockEvent.class, gameGuards::onFluidPlace);
        final HeddleCommands commands = new HeddleCommands(lookup, mergers, sync, medium, chunkHolds, src -> reader(src.getServer().registryAccess()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> commands.register(e.getDispatcher(), e.getBuildContext()));
        // 0.14.0: /heddle test on|off, the test switch for the next launch (B-183), registered always, permission level 4
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> TestSwitchCommand.register(e.getDispatcher()));
        // 0.7.0: the unused right-click (suite/heddle/docs/zone-watches-and-input.md): its switches reach every client through a channel
        useService.setChannel(sync.register(ResourceLocation.fromNamespaceAndPath(MOD_ID, "input"), InputSettings.STREAM_CODEC, server -> ServerConfig.inputSettings()));
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> e.registrar(NETWORK_VERSION).playToServer(UnusedUsePayload.TYPE, UnusedUsePayload.STREAM_CODEC, useService::onPayload));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> useService.forget(e.getEntity().getUUID()));
        listenForTimedInput(modBus);
        listenForScenes(modBus);
        listenForClaims(modBus);
        listenForHolds(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) HeddleClient.init(sync, modBus, container, useService);
        LOG.info("Heddle {} loaded", container.getModInfo().getVersion());
    }

    /** RegisterHeddleEvent, to each mod with its container active; then everything registered in Java is fixed. */
    private void postRegistration() {
        ModLoader.postEventWrapContainerInModOrder(new RegisterHeddleEvent(new Registrar()));
        lookup.fixJava();
        mergers.fix();
        sync.fix();
        medium.fix();
        // a touch guard for H14's row "guard one asker", only with the test switch on (-Dheddle.test=true or /heddle test on) (before the guards are fixed)
        if (ServerConfig.testRun()) actions.registerGuard(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test_guard"), new dev.acemagex.heddle.action.TestTouchGuard());
        actions.fix();
        targets.fix();
        // a describer for minecraft:max_damage, only with the test switch on (-Dheddle.test=true or /heddle test on), for /heddle describe (H4)
        if (ServerConfig.testRun()) describers.register(net.minecraft.core.component.DataComponents.MAX_DAMAGE,
                d -> java.util.List.of(net.minecraft.network.chat.Component.translatable("heddle.describe.test_max_damage", d.value())));
        describers.fix();
        if (ServerConfig.testRun()) {
            // two kinds for the test world's headless rows (suite/heddle/docs/testing.md, H14), only with the test switch on (-Dheddle.test=true or /heddle test on)
            activities.registerKind(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test_low"), ActivityRules.builder().priority(10)
                    .claims(java.util.Set.of(dev.acemagex.heddle.api.Claims.ATTACK)).onLogout(dev.acemagex.heddle.api.Keep.KEEP).survivalOnly().build(),
                    new ActivityListener() { });
            activities.registerKind(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test_high"), ActivityRules.builder().priority(20)
                    .claims(java.util.Set.of(dev.acemagex.heddle.api.Claims.ATTACK)).whenOutranked(dev.acemagex.heddle.api.WhenOutranked.END).build(),
                    new ActivityListener() { });
            // a kind that may hold a timed input, and the timed input handler heddle:test_beat (H16)
            activities.registerKind(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test_timed"), ActivityRules.builder().priority(10)
                    .claims(java.util.Set.of(dev.acemagex.heddle.api.Claims.BEAT, dev.acemagex.heddle.api.Claims.ATTACK)).onLogout(dev.acemagex.heddle.api.Keep.KEEP)
                    .onDeath(dev.acemagex.heddle.api.Keep.KEEP).onChangeDimension(dev.acemagex.heddle.api.Keep.KEEP).build(),
                    new ActivityListener() { });
            timed.registerHandler(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test_beat"), new TestTimedHandler());
            // 0.9.0: a session kind with a distance rule, for H18's anchors that follow an entity or cover an area
            activities.registerKind(ResourceLocation.fromNamespaceAndPath(MOD_ID, "test_session"), ActivityRules.builder().priority(5).maxDistance(8)
                    .onChangeDimension(dev.acemagex.heddle.api.Keep.KEEP).onLogout(dev.acemagex.heddle.api.Keep.KEEP).build(), new ActivityListener() { });
            // 0.24.0: the sources of the server row of stacks in a stack
            dev.acemagex.heddle.parts.PartRows.sources(parts::register);
            // 0.22.0: the service of the chunk holds' server rows
            chunkHolds.registerService(dev.acemagex.heddle.hold.HoldRows.SERVICE, holdRows);
            // 0.10.0: the test scenes' pick handlers, for /heddle test draw and /heddle test scene (testing.md, 0.10.0)
            picks.register(dev.acemagex.heddle.scene.TestSceneCommand.LOCAL, new dev.acemagex.heddle.scene.TestSceneCommand.Handler(false));
            picks.register(dev.acemagex.heddle.scene.TestSceneCommand.WATCHED, new dev.acemagex.heddle.scene.TestSceneCommand.Handler(true));
            // 0.13.0: the carving test round (suite/heddle/docs/testing.md): its handler, commands and watchers
            final dev.acemagex.heddle.scene.TestCarve carve = new dev.acemagex.heddle.scene.TestCarve();
            picks.register(dev.acemagex.heddle.scene.TestCarve.SCENE, carve);
            // 0.16.0: the faces pick's server-side test handler, for H26 (B-187)
            picks.register(dev.acemagex.heddle.scene.TestFacesPick.SCENE, new dev.acemagex.heddle.scene.TestFacesPick(picks));
            // 0.25.0: the pick handler of the server row of a stroke held across a change of dimension
            picks.register(dev.acemagex.heddle.scene.StrokeRows.SCENE, strokeRows);
            NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> carve.register(e.getDispatcher()));
            NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> carve.forget());
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ChunkWatchEvent.Watch.class, e -> carve.onChunkWatch(e.getPlayer(), e.getLevel(), e.getPos()));
            NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, e -> {
                if (e.getEntity() instanceof ServerPlayer p) carve.onStartTracking(p, e.getTarget());
            });
            LOG.warn("Heddle: the test switch is on ({}): {}the test kinds heddle:test_low, heddle:test_high, heddle:test_timed, heddle:test_session, the timed input heddle:test_beat, the describer for minecraft:max_damage, the carving test, the block heddle:test_workpiece, the pick handlers heddle:test_faces and heddle:test_stroke, the chunk hold service heddle:test_hold and the part sources of minecraft:bundle and minecraft:barrier are registered (a test run only)",
                    dev.acemagex.heddle.api.TestSwitch.byProperty() ? "-D" + ServerConfig.TEST_PROPERTY + "=true" : dev.acemagex.heddle.api.TestSwitch.FILE + ", /heddle test",
                    dev.acemagex.heddle.api.TestSwitch.byProperty() ? "fake players may begin activities, and " : "");
        }
        activities.fix();
        timed.fix();
        picks.fix();
        chunkHolds.fix();
        parts.fix();
        LOG.info("Heddle: {} condition, {} {}, {} outcome types; {} mergers; {} sync channels", lookup.ids(RuleKind.CONDITION).size(), lookup.ids(RuleKind.QUANTITY).size(),
                RuleKind.QUANTITY.word, lookup.ids(RuleKind.OUTCOME).size(), mergers.count(), sync.channelIds().size());
    }

    /** The game's events the arbiter answers (suite/heddle/docs/activities.md). */
    private void listenForActivities() {
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) activities.onLogin(p);
        });
        // last, so a mod's own logout listener still sees the set (one made after it, before the player leaves the
        // list, is dropped at the next login: onLogin keeps only a set made for that login's player object)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) activities.onLogout(p);
        });
        // a listener may cancel a death (ServerPlayer.die returns), so act last and never on a cancelled one
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) activities.onDeath(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) activities.onChangeDimension(p);
        });
        // leaving the End through the credits is a respawn (PlayerList.respawn), with no PlayerChangedDimensionEvent
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.isEndConquered() && e.getEntity() instanceof ServerPlayer p) activities.onChangeDimension(p);
        });
        // the change is checked at the player's next tick, so a change another listener cancels ends nothing
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, PlayerEvent.PlayerChangeGameModeEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) activities.onGameMode(p, e.getNewGameMode());
        });
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, e -> {
            if (e.getPlayer() == null) activities.onReload(e.getPlayerList().getServer());
        });
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) activities.onTick(p);
        });
    }

    /** Timed input's payloads and the game's events it answers (suite/heddle/docs/timed-input.md). */
    private void listenForTimedInput(final IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            final var r = e.registrar(NETWORK_VERSION);
            r.playToClient(TimedPayloads.Start.TYPE, TimedPayloads.Start.STREAM_CODEC, (p, ctx) -> TimedClientBridge.receive(p));
            r.playToClient(TimedPayloads.Stop.TYPE, TimedPayloads.Stop.STREAM_CODEC, (p, ctx) -> TimedClientBridge.receive(p));
            r.playToServer(TimedPayloads.Hit.TYPE, TimedPayloads.Hit.STREAM_CODEC, (p, ctx) -> {
                if (ctx.player() instanceof ServerPlayer sp) timed.receiveHit(sp, p, System.nanoTime());
            });
            r.playToServer(TimedPayloads.Mistimed.TYPE, TimedPayloads.Mistimed.STREAM_CODEC, (p, ctx) -> {
                if (ctx.player() instanceof ServerPlayer sp) timed.receiveMistimed(sp, p, System.nanoTime());
            });
        });
        // before the arbiter's own logout (LOWEST), which saves the spec each run leaves with its activity
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) timed.onLogout(p);
        });
        // after the arbiter's own (which may end the owner), a respawn or a change of dimension starts a new run
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) timed.onRestart(p);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) timed.onRestart(p);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, PlayerTickEvent.Post.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) timed.onTick(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class, timed::onLeftClick);
        if (ServerConfig.testRun()) {
            // /heddle test timed, for the author's check of timed input in the game (suite/heddle/docs/testing.md, section 4)
            final TestTimedCommand command = new TestTimedCommand(activities, timed);
            NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> command.register(e.getDispatcher()));
            // 0.10.0: /heddle test scene, the watched round's server half (suite/heddle/docs/testing.md, 0.10.0)
            final dev.acemagex.heddle.scene.TestSceneCommand scene = new dev.acemagex.heddle.scene.TestSceneCommand();
            NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> scene.register(e.getDispatcher()));
            // 0.18.1: /heddle test row <name>, the zone watch's rows for a bare server (testing/world.json, B-202)
            final dev.acemagex.heddle.zone.WatchRows rows = new dev.acemagex.heddle.zone.WatchRows(zoneWatches);
            NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> rows.register(e.getDispatcher()));
            NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> dev.acemagex.heddle.target.TargetRows.register(e.getDispatcher()));
            NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> rows.tick());
        }
    }

    /**
     * 0.11.0's input claims (suite/heddle/docs/claims.md): their two messages to a client, the end-of-tick sending, and
     * the whole set on login, dimension change and respawn; cleared on level unload and server stop.
     */
    private void listenForClaims(final IEventBus modBus) {
        dev.acemagex.heddle.claim.ClaimClientBridge.clearWith(inputClaims::clearClient);
        // 0.11.0: armour changes posted again as WornChangeEvent (the Curios hook posts its own)
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent.class, worn::onEquipmentChange);
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            final var r = e.registrar(NETWORK_VERSION);
            r.playToClient(dev.acemagex.heddle.claim.ClaimPayloads.Changes.TYPE, dev.acemagex.heddle.claim.ClaimPayloads.Changes.STREAM_CODEC,
                    (p, ctx) -> inputClaims.receive(p));
            r.playToClient(dev.acemagex.heddle.claim.ClaimPayloads.Kinds.TYPE, dev.acemagex.heddle.claim.ClaimPayloads.Kinds.STREAM_CODEC,
                    (p, ctx) -> inputClaims.receive(p));
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> inputClaims.onServerTick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> inputClaims.onServerStopped());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l) inputClaims.onLevelUnload(l);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) inputClaims.onLogin(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) inputClaims.sendDimension(p);
        });
        // every respawn, the End's credits included (a respawn with no PlayerChangedDimensionEvent)
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) inputClaims.sendDimension(p);
        });
    }

    /** 0.22.0's chunk holds: NeoForge's ticket controller, the end of each server tick, and the rows of a test run. */
    private void listenForHolds(final IEventBus modBus) {
        modBus.addListener(net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent.class, chunkHolds::registerController);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> chunkHolds.onServerTick(e.getServer()));
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> chunkHolds.onServerStopped());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l) chunkHolds.onLevelUnload(l);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Load.class, e -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel) chunkHolds.onLevelLoad();
        });
        if (!ServerConfig.testRun()) return;
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> holdRows.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> holdRows.tick());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ChunkEvent.Load.class, holdRows::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> clockRows.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> new dev.acemagex.heddle.parts.PartRows(parts).register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> dev.acemagex.heddle.scene.TextRows.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> clockRows.tick());
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> strokeRows.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> strokeRows.tick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> strokeRows.forget());
    }

    /**
     * 0.10.0's payloads (suite/heddle/docs/scenes-picking-and-effects.md): a pick to the server, an effect and the test scene to a client;
     * 0.11.0 adds effect runs and their stops, and the server's live runs.
     */
    private void listenForScenes(final IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, e -> {
            final var r = e.registrar(NETWORK_VERSION);
            // taken in on the network's thread for the moment it arrived, then handled on the server's, as every other payload is
            r.executesOn(net.neoforged.neoforge.network.registration.HandlerThread.NETWORK).playToServer(dev.acemagex.heddle.scene.ScenePayloads.Pick.TYPE,
                    dev.acemagex.heddle.scene.ScenePayloads.Pick.STREAM_CODEC, (p, ctx) -> {
                        final long arrived = System.nanoTime();
                        ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) picks.receive(sp, p.report(), arrived);
                        });
                    });
            r.playToClient(dev.acemagex.heddle.scene.ScenePayloads.Effect.TYPE, dev.acemagex.heddle.scene.ScenePayloads.Effect.STREAM_CODEC,
                    (p, ctx) -> dev.acemagex.heddle.scene.SceneClientBridge.receive(p));
            r.playToClient(dev.acemagex.heddle.scene.ScenePayloads.TestScene.TYPE, dev.acemagex.heddle.scene.ScenePayloads.TestScene.STREAM_CODEC,
                    (p, ctx) -> dev.acemagex.heddle.scene.SceneClientBridge.receive(p));
            // 0.13.0: the carving test round's messages (used only with the test switch on (-Dheddle.test=true or /heddle test on); registered always, as the test scene's)
            r.playToClient(dev.acemagex.heddle.scene.ScenePayloads.TestCarve.TYPE, dev.acemagex.heddle.scene.ScenePayloads.TestCarve.STREAM_CODEC,
                    (p, ctx) -> dev.acemagex.heddle.scene.SceneClientBridge.receive(p));
            r.playToServer(dev.acemagex.heddle.scene.ScenePayloads.TestCarveAsk.TYPE, dev.acemagex.heddle.scene.ScenePayloads.TestCarveAsk.STREAM_CODEC, (p, ctx) -> {
                final dev.acemagex.heddle.scene.TestCarve carve = dev.acemagex.heddle.scene.TestCarve.instance();
                if (carve != null && ctx.player() instanceof ServerPlayer sp) carve.onAsk(sp, p.target());
            });
            // 0.11.0: effect runs (suite/heddle/docs/scenes-picking-and-effects.md)
            r.playToClient(dev.acemagex.heddle.scene.ScenePayloads.EffectRunMsg.TYPE, dev.acemagex.heddle.scene.ScenePayloads.EffectRunMsg.STREAM_CODEC,
                    (p, ctx) -> dev.acemagex.heddle.scene.SceneClientBridge.receive(p));
            r.playToClient(dev.acemagex.heddle.scene.ScenePayloads.EffectStop.TYPE, dev.acemagex.heddle.scene.ScenePayloads.EffectStop.STREAM_CODEC,
                    (p, ctx) -> dev.acemagex.heddle.scene.SceneClientBridge.receive(p));
        });
        // 0.11.0: the server's live effect runs, and the players who start tracking them late
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.tick.ServerTickEvent.Post.class, e -> effects.onServerTick());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> effects.onServerStopped());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel l) effects.onLevelUnload(l);
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent.class, e -> effects.onChunkSent(e.getPlayer(), e.getLevel(), e.getPos()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.StartTracking.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) effects.onStartTracking(p, e.getTarget());
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class, e -> {
            final net.minecraft.world.entity.Entity.RemovalReason why = e.getEntity().getRemovalReason();
            if (!e.getLevel().isClientSide() && why != null && why.shouldDestroy()) effects.onEntityRemoved(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) effects.onPlayerMoved(p);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) effects.onPlayerMoved(p);
        });
        // a stroke still open ends with a cancel to its handler (suite/heddle/docs/scenes-picking-and-effects.md)
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) picks.endStroke(p, true);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) picks.endStroke(p, false);
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, e -> {
            if (e.getEntity() instanceof ServerPlayer p) picks.endStroke(p, false);
        });
        // leaving the End through the credits is a respawn with no PlayerChangedDimensionEvent (as for activities)
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, e -> {
            if (e.isEndConquered() && e.getEntity() instanceof ServerPlayer p) picks.endStroke(p, false);
        });
    }

    private Reader reader(final HolderLookup.Provider registries) {
        final Reader r = serverReader;
        if (r != null && sameRegistries(r, registries)) return r;
        final Reader made = new Reader(lookup, registries);
        serverReader = made;
        return made;
    }

    private static boolean sameRegistries(final Reader r, final HolderLookup.Provider registries) {
        return r.registries() == registries;
    }

    /** Checks that an ID is in the namespace of the mod registering it. */
    private static void checkNamespace(final String what, final ResourceLocation id) {
        final String active = ModLoadingContext.get().getActiveNamespace();
        if (!id.getNamespace().equals(active)) {
            throw new IllegalArgumentException("Heddle: " + what + " " + id + " must be in the namespace of the mod registering it (" + active + ")");
        }
    }

    private final class Registrar implements RegisterHeddleEvent.Registrar {
        @Override
        public void condition(final ResourceLocation id, final ConditionType type) {
            checkNamespace("condition type", id);
            lookup.registerJava(RuleKind.CONDITION, id, type);
        }

        @Override
        public void quantity(final ResourceLocation id, final QuantityType type) {
            checkNamespace(RuleKind.QUANTITY.word + " type", id);
            lookup.registerJava(RuleKind.QUANTITY, id, type);
        }

        @Override
        public void outcome(final ResourceLocation id, final OutcomeType type) {
            checkNamespace("outcome type", id);
            lookup.registerJava(RuleKind.OUTCOME, id, type);
        }

        @Override
        public <T> void merger(final DataComponentType<T> type, final Merger<T> merger) {
            mergers.register(type, merger);
        }

        @Override
        public <T> SyncChannel<T> syncChannel(final ResourceLocation id, final StreamCodec<? super RegistryFriendlyByteBuf, T> codec,
                final Function<MinecraftServer, T> serverValue) {
            checkNamespace("sync channel", id);
            return sync.register(id, codec, serverValue);
        }

        @Override
        public void mediumEngine(final ResourceLocation id, final MediumEngine engine) {
            checkNamespace("medium engine", id);
            medium.registerJava(id, java.util.Objects.requireNonNull(engine, "engine"));
        }

        @Override
        public void touchGuard(final ResourceLocation id, final TouchGuard guard) {
            checkNamespace("touch guard", id);
            actions.registerGuard(id, guard);
        }

        @Override
        public void activityKind(final ResourceLocation id, final ActivityRules rules, final ActivityListener listener) {
            checkNamespace("activity kind", id);
            activities.registerKind(id, java.util.Objects.requireNonNull(rules, "rules"), java.util.Objects.requireNonNull(listener, "listener"));
        }

        @Override
        public void timedInput(final ResourceLocation id, final TimedInputHandler handler) {
            checkNamespace("timed input", id);
            timed.registerHandler(id, handler);
        }

        @Override
        public void targetKind(final ResourceLocation id, final dev.acemagex.heddle.api.TargetKind kind) {
            checkNamespace("kind of target", id);
            targets.register(id, kind);
        }

        @Override
        public <T> void describer(final DataComponentType<T> type, final dev.acemagex.heddle.api.Describer<T> describer) {
            describers.register(type, describer);
        }

        @Override
        public void pickHandler(final ResourceLocation id, final dev.acemagex.heddle.api.PickHandler handler) {
            checkNamespace("pick handler", id);
            picks.register(id, handler);
        }

        @Override
        public void chunkHolds(final ResourceLocation id, final dev.acemagex.heddle.api.HoldListener listener) {
            checkNamespace("chunk hold service", id);
            chunkHolds.registerService(id, listener);
        }

        @Override
        public void parts(final net.minecraft.world.item.Item item, final dev.acemagex.heddle.api.PartSource source) {
            parts.register(item, source);
        }
    }

    private final class Services implements HeddleApi.Services {
        @Override
        public RuleReader rules() {
            final MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                throw new IllegalStateException("Heddle: HeddleApi.rules() needs a running server; in AddReloadListenerEvent use HeddleApi.rules(event.getServerResources().getRegistryLookup())");
            }
            return reader(server.registryAccess());
        }

        @Override
        public RuleReader rules(final HolderLookup.Provider registries) {
            return reader(registries);
        }

        @Override
        public RuleTypes types() {
            return lookup;
        }

        @Override
        public Mergers mergers() {
            return mergers;
        }

        @Override
        public Medium medium() {
            return medium;
        }

        @Override
        public ToolRules tools() {
            return tools;
        }

        @Override
        public PlayerActions actions() {
            return actions;
        }

        @Override
        public Activities activities() {
            return activities;
        }

        @Override
        public TimedInputs timedInputs() {
            return timed;
        }

        @Override
        public dev.acemagex.heddle.api.Targets targets() {
            return targets;
        }

        @Override
        public dev.acemagex.heddle.api.Describers describers() {
            return describers;
        }

        @Override
        public dev.acemagex.heddle.api.ZoneWatches zoneWatches() {
            return zoneWatches;
        }

        @Override
        public dev.acemagex.heddle.api.Effects effects() {
            return effects;
        }

        @Override
        public dev.acemagex.heddle.api.InputClaims inputClaims() {
            return inputClaims;
        }

        @Override
        public dev.acemagex.heddle.api.Worn worn() {
            return worn;
        }

        @Override
        public dev.acemagex.heddle.api.ChunkHolds chunkHolds() {
            return chunkHolds;
        }

        @Override
        public dev.acemagex.heddle.api.StackParts parts() {
            return parts;
        }
    }
}
