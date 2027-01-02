package dev.acemagex.heddle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.BlockCues;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.PlayerDataClient;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.UnusedUseClientHandler;
import dev.acemagex.heddle.api.client.ClientTimedInput;
import dev.acemagex.heddle.api.client.HudPiece;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import dev.acemagex.heddle.api.client.TimedInputClientHandler;
import dev.acemagex.heddle.timed.TimedClientBridge;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import dev.acemagex.heddle.input.UnusedUseService;
import dev.acemagex.heddle.sync.SyncService;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import java.util.HashSet;
import java.util.Set;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/** Heddle's client side: reached only when running on a client (Heddle's constructor checks the dist). */
public final class HeddleClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = new HashSet<>();
    /** The unused right-click's client half, reached by Heddle's mixin on Minecraft.startUseItem. */
    private static volatile UseReports uses;

    private HeddleClient() {
    }

    public static void init(final SyncService sync, final IEventBus modBus, final ModContainer container, final UnusedUseService useService) {
        final UseReports useReports = new UseReports(useService::clientSettings);
        uses = useReports;
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Pre.class, e -> guard("the use key (mouse)", () -> useReports.onMouse(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> guard("the use key (keyboard)", () -> useReports.onKey(e)));
        // 0.7.0: timed input's client half (suite/heddle/docs/timed-input.md)
        final TimedClient timed = new TimedClient();
        final HudLayer hud = new HudLayer();
        TimedClientBridge.set(p -> guard("a timed input message", () -> timed.receive(p)));
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Pre.class, e -> guard("the attack key (mouse)", () -> timed.onMouse(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> guard("the attack key (keyboard)", () -> timed.onKey(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> guard("a timed input's strike", () -> timed.onAttack(e)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("a timed input's tick", timed::onTick));
        // B-138: the beat's sound on the frame (sound_on_frame) and the timing readout's frames
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> guard("a timed input's frame", timed::onFrame));
        final TimingCommand timing = new TimingCommand(timed.readout());
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle timing", () -> timing.register(e.getDispatcher())));
        // B-138: the calibration rounds, for ordinary play
        final CalibrateCommand calibrate = new CalibrateCommand(timed);
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle calibrate", () -> calibrate.register(e.getDispatcher())));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> guard("a calibration's frame", calibrate::frame));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderGuiEvent.Post.class, e -> guard("a calibration's square", () -> calibrate.gui(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Pre.class, e -> guard("a calibration's tap (mouse)", () -> calibrate.mouse(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> guard("a calibration's tap (keyboard)", () -> calibrate.key(e)));
        // at HIGHEST, before the picker (HIGH, 0.10.0): while a round runs the attack key only taps, never a pick (the picker
        // hears no cancelled event)
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, InputEvent.InteractionKeyMappingTriggered.class,
                e -> guard("a calibration's attack", () -> calibrate.attack(e)));
        // RegisterHeddleClientEvent, to each mod with its container active, during client setup
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> guard("RegisterHeddleClientEvent",
                () -> ModLoader.postEventWrapContainerInModOrder(new RegisterHeddleClientEvent(new Registrar(useReports, timed, hud, () -> sceneParts.scenes()))))));
        // 0.7.0: the HUD row, one GUI layer above the crosshair (suite/heddle/docs/client-cues-and-hud.md)
        modBus.addListener(RegisterGuiLayersEvent.class, e -> guard("the HUD layer", () -> e.registerAbove(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath("heddle", "pieces"), hud)));
        final CueService cues = new CueService();
        final OutlineService outlines = new OutlineService();
        final PlayerDataListeners playerData = new PlayerDataListeners();
        playerData.install();
        // 0.10.0: scenes, picking and the effect slot (suite/heddle/docs/scenes-picking-and-effects.md)
        final ClientEntities entities = new ClientEntities();
        final SceneService scenes = new SceneService();
        final Picker picker = new Picker(scenes, entities, timed);
        final Hooks hooks = Hooks.load(Hooks.ownFile(), net.neoforged.fml.ModList.get()::isLoaded);
        final SceneDraw draw = new SceneDraw(scenes, entities, picker, hooks);
        final EffectPlayer effects = new EffectPlayer(entities, hooks);
        sceneParts = new SceneParts(scenes, picker, hooks, effects);
        useReports.holdBackWhile(picker::takesUse);
        // 0.11.0: a client's input claim reads the local player's crosshair and the picker's hover (suite/heddle/docs/claims.md)
        dev.acemagex.heddle.claim.ClaimClientBridge.set(p -> {
            final net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            return p == mc.player ? java.util.Optional.ofNullable(mc.hitResult) : java.util.Optional.empty();
        }, (p, button) -> p == net.minecraft.client.Minecraft.getInstance().player && picker.takes(button));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut.class,
                e -> guard("the input claims' logout", dev.acemagex.heddle.claim.ClaimClientBridge::loggedOut));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent.class, e -> guard("an entity joining", () -> entities.onJoin(e)));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent.class, e -> guard("an entity leaving", () -> entities.onLeave(e)));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, e -> guard("a level unloading", () -> entities.onUnload(e)));
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> guard("picking", () -> picker.onRenderStage(e)));
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> guard("drawing scenes", () -> draw.render(e)));
        // 0.27.0: last of all, since it clears the depth, which another mod may read at the same stage
        final FrontDraw front = new FrontDraw(scenes, entities, draw);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> guard("scenes in front, as a frame begins", front::frame));
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, RenderLevelStageEvent.class, e -> guard("drawing scenes in front", () -> front.render(e)));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Post.class, e -> guard("a frame's end for GeckoLib props", () -> hooks.geo().ifPresent(GeoHook::endFrame)));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block.class, e -> guard("the pick's outline", () -> picker.onBlockHighlight(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Pre.class, e -> guard("a pick's key (mouse)", () -> picker.onMouse(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> guard("a pick's key (keyboard)", () -> picker.onKey(e)));
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, InputEvent.InteractionKeyMappingTriggered.class,
                e -> guard("a pick's press", () -> picker.onInteraction(e)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("a pick's tick", picker::onTick));
        // LOWEST: another mod may cancel the screen, or put none in its place, and then nothing opens
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.client.event.ScreenEvent.Opening.class, e -> guard("a screen over a pick", () -> {
            if (e.getNewScreen() != null) picker.onScreen();
        }));
        // 0.11.0: effect runs count down and replay each tick; a beam is aimed each frame (suite/heddle/docs/scenes-picking-and-effects.md)
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("an effect run's tick", effects::tick));
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> guard("an effect run's frame", effects::frame));
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent.class, e -> e.registerReloadListener(effects));
        // 0.13.0: a resource reload moves the atlas, whose coordinates a body's buffer has baked in
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent.class,
                e -> e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> {
                    draw.bodies.invalidate();
                    draw.weaves.invalidate();
                }));
        // 0.26.1: and may bring other fonts, whose widths the kept layouts of texts were made with
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent.class,
                e -> e.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) rm -> scenes.resourcesReloaded()));
        modBus.addListener(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional.class, e -> guard("prop models", () -> PropModels.register(e)));
        dev.acemagex.heddle.scene.SceneClientBridge.set(p -> guard("a scene message", () -> receive(p, scenes, effects)));
        HeddleClientApi.install(new Services(cues, playerData, timed, scenes, effects, picker, outlines, hooks));
        // the test timed input's client half, for the author's check (suite/heddle/docs/testing.md, section 4)
        if (dev.acemagex.heddle.ServerConfig.testRun()) {
            timed.register(ResourceLocation.fromNamespaceAndPath("heddle", "test_beat"), new TestTimedClient(cues));
            // two HUD pieces for the author's check of the row (testing.md, section 4)
            hud.register(ResourceLocation.fromNamespaceAndPath("heddle", "test_bar"), new TestHudPieces.Bar());
            hud.register(ResourceLocation.fromNamespaceAndPath("heddle", "test_beat_square"), new TestHudPieces.BeatSquare());
        }
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, ClientConfig.FILE);
        modBus.addListener(ModConfigEvent.Loading.class, e -> guard("config loading", () -> {
            if (e.getConfig().getSpec() == ClientConfig.SPEC) ClientConfig.refresh();
        }));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> guard("config reloading", () -> {
            if (e.getConfig().getSpec() == ClientConfig.SPEC) ClientConfig.refresh();
        }));
        final CueCommand command = new CueCommand(cues);
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle cue", () -> command.register(e.getDispatcher())));
        // 0.9.0 (H4): /heddle describe, the described lines of the held stack
        final DescribeCommand describe = new DescribeCommand();
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle describe", () -> describe.register(e.getDispatcher())));
        // 0.13.0: /heddle look, the carving settings set from the game (suite/heddle/docs/commands.md)
        final LookCommand look = new LookCommand();
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle look", () -> look.register(e.getDispatcher())));
        // 0.26.0: /heddle effects, the tools of whoever makes them
        final EffectsCommand effectsCommand = new EffectsCommand(effects);
        // the game leaves the last particles' blending set, and with no clouds the rain would be drawn with it
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> {
            if (e.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        });
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle effects", () -> effectsCommand.register(e.getDispatcher())));
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, cues::render);
        // 0.13.0: one pass for every see-through drawing, in a fixed order: face outlines, block outlines
        // (0.12.0's, which listened itself), chip outlines, x-ray guides (suite/heddle/docs/client-outlines.md; 0.18.2)
        final GuideDraw guides = new GuideDraw();
        draw.guides = guides;   // 0.16.1: the depth copy is taken in the scene pass, before the bodies
        draw.outlines = outlines;   // 0.18.2: the face outlines' own copy too, and what is cut out of them
        outlines.scenes = draw::record;
        final SeeThroughPass seeThrough = new SeeThroughPass(outlines, scenes, entities, guides);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> guard("the see-through pass", () -> seeThrough.render(e)));
        // A cue belongs to the level it was shown in: a respawn or a change of dimension makes a new client player
        // (Clone), and leaving the world ends them all.
        // A respawn makes a client player with no attachments, and the server sends again only the values it kept
        // (copyOnDeath, and every value after travel), after the respawn: so every PlayerData is cleared here and the
        // kept ones come back through onUpdate a moment later.
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.Clone.class, e -> {
            guard("timed input at a respawn", timed::clear);
            cues.clear();
            outlines.clear();
            playerData.clearAll();
            guard("scenes at a respawn", () -> sceneParts.clear(false));
        });
        final Runnable left = () -> {
            guard("timed input at logout", timed::clear);
            sync.clearClient();
            cues.clear();
            outlines.clear();
            playerData.clearAll();
            guard("scenes at logout", () -> sceneParts.clear(true));
            guard("the x-ray guide's picture at logout", guides::close);
        };
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            left.run();
            guard("the entities at logout", () -> entities.onLogout(e.getPlayer()));
        });
        // Another server behind the same connection (a proxy's) is entered with no logging out said and no Clone.
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, ClientPlayerNetworkEvent.LoggingIn.class, e -> {
            guard("the input claims' login", dev.acemagex.heddle.claim.ClaimClientBridge::loggedOut);
            left.run();
            guard("the entities at login", () -> entities.onLogin(e.getPlayer()));
        });
        if (dev.acemagex.heddle.ServerConfig.testRun()) {
            // /heddle test draw and the watched round's client half, for the author's check (suite/heddle/docs/testing.md, 0.10.0)
            final TestDraw test = new TestDraw(scenes, effects, hooks, outlines, front.cost, draw.cost);
            scenes.register(TestDraw.LOCAL, test.listener());
            scenes.register(TestDraw.WATCHED, test.watchedListener());
            NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle test draw", () -> test.register(e.getDispatcher())));
            NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("/heddle test draw's tick", test::tick));
            testDraw = test;
            // 0.13.0: the carving test round's client half (suite/heddle/docs/testing.md); its frame hook runs after the picker's
            final TestCarveClient carve = new TestCarveClient(scenes, picker);
            scenes.register(dev.acemagex.heddle.scene.TestCarve.SCENE, carve.listener());
            NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> guard("the carving test's frame", () -> carve.frame(e)));
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, InputEvent.MouseScrollingEvent.class,
                    e -> guard("the carving test's chip size", () -> carve.scroll(e)));
            NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/heddle test chip", () -> carve.register(e.getDispatcher())));
            testCarve = carve;
        }
    }

    /** 0.10.0's client parts, for clearing at a level change and for the registrar. */
    private record SceneParts(SceneService scenes, Picker picker, Hooks hooks, EffectPlayer effects) {
        void clear(final boolean logout) {
            picker.clear();
            scenes.clear();
            hooks.geo().ifPresent(GeoHook::clear);
        }
    }

    private static volatile SceneParts sceneParts;
    private static volatile TestDraw testDraw;
    private static volatile TestCarveClient testCarve;

    /** A scene message from the server: an effect to play, or (under the test flag) the watched test scene. */
    private static void receive(final net.minecraft.network.protocol.common.custom.CustomPacketPayload p, final SceneService scenes, final EffectPlayer effects) {
        if (p instanceof dev.acemagex.heddle.scene.ScenePayloads.Effect e) {
            effects.play(e.call());
        } else if (p instanceof dev.acemagex.heddle.scene.ScenePayloads.EffectRunMsg r) {
            effects.receive(r);
        } else if (p instanceof dev.acemagex.heddle.scene.ScenePayloads.EffectStop s) {
            effects.receive(s);
        } else if (p instanceof dev.acemagex.heddle.scene.ScenePayloads.TestScene s) {
            final TestDraw test = testDraw;
            if (test != null) test.watched(s);
        } else if (p instanceof dev.acemagex.heddle.scene.ScenePayloads.TestCarve c) {
            final TestCarveClient carve = testCarve;
            if (carve != null) carve.receive(c);
        }
    }

    /** Heddle's mixin, at the start of Minecraft.startUseItem. */
    public static void useHead(final Minecraft mc) {
        final UseReports u = uses;
        if (u != null) guard("the right-click's start", () -> u.head(mc));
    }

    /** Heddle's mixin, at the last instruction of Minecraft.startUseItem. */
    public static void useTail(final Minecraft mc) {
        final UseReports u = uses;
        if (u != null) guard("the right-click's end", () -> u.tail(mc));
    }

    /** Checks that an ID is in the namespace of the mod registering it. */
    private static void checkNamespace(final String what, final ResourceLocation id) {
        final String active = ModLoadingContext.get().getActiveNamespace();
        if (!id.getNamespace().equals(active)) {
            throw new IllegalArgumentException("Heddle: " + what + " " + id + " must be in the namespace of the mod registering it (" + active + ")");
        }
    }

    private record Registrar(UseReports uses, TimedClient timed, HudLayer hud, java.util.function.Supplier<SceneService> scenes) implements RegisterHeddleClientEvent.Registrar {
        @Override
        public void scene(final ResourceLocation id, final dev.acemagex.heddle.api.client.SceneListener listener) {
            checkNamespace("scene", id);
            scenes.get().register(id, java.util.Objects.requireNonNull(listener, "listener"));
        }

        @Override
        public void hudPiece(final ResourceLocation id, final HudPiece piece) {
            checkNamespace("HUD piece", id);
            hud.register(id, java.util.Objects.requireNonNull(piece, "piece"));
        }

        @Override
        public void unusedUse(final ResourceLocation id, final UnusedUseClientHandler handler) {
            checkNamespace("unused right-click handler", id);
            uses.register(id, java.util.Objects.requireNonNull(handler, "handler"));
        }

        @Override
        public void timedInput(final ResourceLocation id, final TimedInputClientHandler handler) {
            checkNamespace("client timed input handler", id);
            timed.register(id, java.util.Objects.requireNonNull(handler, "handler"));
        }
    }

    /** A listener's failure is logged once and the game goes on without that piece (a throw from a mod-bus listener breaks every mod after it). */
    private static void guard(final String what, final Runnable r) {
        try {
            r.run();
        } catch (final RuntimeException e) {
            if (FAILED.add(what)) LOG.error("Heddle: {} failed", what, e);
        }
    }

    private record Services(CueService cueService, PlayerDataListeners listeners, TimedClient timed, SceneService sceneService, EffectPlayer effectPlayer,
                            Picker picker, OutlineService outlineService, Hooks hooks) implements HeddleClientApi.Services {
        @Override
        public net.minecraft.client.resources.model.BakedModel withOwnFaces(final net.minecraft.client.resources.model.BakedModel model) {
            return hooks.withOwnFaces(model);
        }

        @Override
        public dev.acemagex.heddle.api.client.BlockOutlines outlines() {
            return outlineService;
        }

        @Override
        public dev.acemagex.heddle.api.client.Scenes scenes() {
            return sceneService;
        }

        @Override
        public dev.acemagex.heddle.api.client.ClientEffects effects() {
            return effectPlayer;
        }

        @Override
        public dev.acemagex.heddle.api.client.SpellFiles spellFiles() {
            return effectPlayer.spellFiles();
        }

        @Override
        public dev.acemagex.heddle.api.client.Picks picks() {
            return picker;
        }

        @Override
        public java.util.Optional<ClientTimedInput> timedInput() {
            return timed.running();
        }

        @Override
        public BlockCues cues() {
            return cueService;
        }

        @Override
        public PlayerDataClient playerData() {
            return listeners;
        }
    }
}
