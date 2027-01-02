package dev.acemagex.stint.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.RegisterStintClientEvent;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.api.client.StintClientApi;
import dev.acemagex.stint.net.ClientSink;
import dev.acemagex.stint.net.MarkNote;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Stint's client entry point: constructed only on a physical client, as Knack's {@code KnackClient} is, so no class in
 * {@code dev.acemagex.stint.client} is loaded on a dedicated server and common code never names one (rule 4). Keeps the
 * client's map of records, attaches the mark's note to Heddle's unused right-click, sends acts, and posts
 * {@link RegisterStintClientEvent}. Since 0.2.0 it draws the vein's mechanics on Heddle's scenes (docs/veins.md).
 */
@Mod(value = Stint.MOD_ID, dist = Dist.CLIENT)
public final class StintClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Map<ResourceLocation, StepClient<?>> CLIENTS = new TreeMap<>();
    /** 0.9.0: live mechanics' client halves. */
    private static final Map<ResourceLocation, dev.acemagex.stint.api.client.LiveClient<?>> LIVES = new TreeMap<>();
    private static volatile boolean fixed;

    public StintClient(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, WordsConfig.SPEC);
        dev.acemagex.stint.client.golem.GolemClient.register(modBus);
        final ClientMap map = new ClientMap(id -> Stint.registry().type(id), id -> Optional.ofNullable(CLIENTS.get(id)),
                id -> Stint.registry().mechanic(id), id -> Optional.ofNullable(LIVES.get(id)));
        ClientSink.Holder.sink = map;
        StintClientApi.install(map);
        // 0.22.0: the words beside a piece of work
        final BesideWork beside = new BesideWork(map::at);
        CarveClient.INSTANCE.chipped = beside::chipped;
        modBus.addListener(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent.class, e -> e.registerAboveAll(BesideWork.LAYER, beside::screen));
        // the mark's note: a hash of the record this client holds at the block or entity clicked, 0 for none (net/MarkNote)
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.unusedUse(Stint.NOTE, click -> {
            final Optional<ClientRecord> seen = switch (click.hit()) {
                case BlockHitResult b -> map.at(b.getBlockPos());
                case EntityHitResult en -> map.of(en.getEntity());
                default -> Optional.empty();
            };
            return OptionalLong.of(MarkNote.of(seen.map(ClientRecord::identity)));
        }));
        dev.acemagex.stint.client.pattern.EditorInput.register(modBus);
        TableInput.register(modBus);
        // 0.2.0: the vein's client halves (docs/veins.md)
        final BeatClient beat = new BeatClient(map::byKey);
        modBus.addListener(RegisterHeddleClientEvent.class, e -> {
            e.scene(PropScene.ID, new PropScene());
            e.scene(dev.acemagex.stint.step.SetPropsPicks.SCENE, SetPropsClient.INSTANCE);
            e.scene(BeatClient.SCENE, beat);
            e.scene(dev.acemagex.stint.step.RecallPicks.SCENE, RecallClient.INSTANCE);
            // 0.7.0: carving and tracing
            e.scene(CarveClient.SCENE, CarveClient.INSTANCE);
            // 0.7.1 (B-189): every loaded workpiece's plain view; 0.7.0 put it without registering it, and Heddle refuses that
            // it holds only a drawing, no picks, so its listener does nothing
            e.scene(CarveClient.VIEW, new dev.acemagex.heddle.api.client.SceneListener() { });
            e.scene(TraceClient.SCENE, TraceClient.INSTANCE);
            // 0.8.0: the hammer's volumes, and the time left
            e.scene(dev.acemagex.stint.step.HammerPicks.SCENE, HammerClient.INSTANCE);
            // 0.18.0: the rock sounded and struck
            e.scene(dev.acemagex.stint.step.SoundPicks.SCENE, SoundClient.INSTANCE);
            // 0.11.0: the chisel's line
            e.scene(dev.acemagex.stint.step.ChiselPicks.SCENE, ChiselClient.INSTANCE);
            // 0.29.0: the sheets on boards
            e.scene(LinkClient.SCENE, LinkClient.INSTANCE);
            // 0.31.0: what lies on tracing tables
            e.scene(TableClient.SCENE, TableClient.INSTANCE);
            // and a finish's light over it: drawings alone, no picks
            e.scene(LightClient.SCENE, new dev.acemagex.heddle.api.client.SceneListener() { });
            e.hudPiece(ClockPiece.ID, new ClockPiece(map::all));
            // B-197: the pattern editor, whose bodies have no picks (it casts its own ray)
            e.scene(dev.acemagex.stint.client.pattern.EditorClient.SCENE, new dev.acemagex.heddle.api.client.SceneListener() { });
            e.timedInput(dev.acemagex.stint.step.BeatStep.KIND, beat);
        });
        modBus.addListener(RegisterStintClientEvent.class, e -> {
            e.stepClient(dev.acemagex.stint.step.SetProps.ID, SetPropsClient.INSTANCE);
            e.stepClient(dev.acemagex.stint.step.BeatStep.ID, beat);
            e.stepClient(dev.acemagex.stint.step.Drive.ID, DriveClient.INSTANCE);
            e.stepClient(dev.acemagex.stint.step.RecallStep.ID, RecallClient.INSTANCE);
            e.stepClient(dev.acemagex.stint.step.CarveStep.ID, CarveClient.INSTANCE);
            e.stepClient(dev.acemagex.stint.step.TraceStep.ID, TraceClient.INSTANCE);
            e.stepClient(dev.acemagex.stint.step.ChiselStep.ID, ChiselClient.INSTANCE);
            e.stepClient(dev.acemagex.stint.step.SoundStep.ID, SoundClient.INSTANCE);
        });
        // 0.24.0: ahead of the game's own word to the server of the slot chosen
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Pre.class, e -> ToolInHand.INSTANCE.tick());
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.ClientTickEvent.Post.class, e -> {
            SetPropsClient.INSTANCE.tick();
            DriveClient.INSTANCE.tick();
            RecallClient.INSTANCE.tick();
            RevealClient.INSTANCE.tick();
            CarveClient.INSTANCE.tick();
            TraceClient.INSTANCE.tick();
            ChiselClient.INSTANCE.tick();
            SoundClient.INSTANCE.tick();
            LinkClient.INSTANCE.tick();
            TableClient.INSTANCE.tick();
            TableInput.INSTANCE.tick();
            beside.tick();
        });
        // 0.33.0: a click brings up the words; told of cancelled ones too, since Heddle cancels those a pick volume takes
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, true, net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered.class, beside::clicked);
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.LevelEvent.Unload.class, e -> {
            if (!e.getLevel().isClientSide()) return;
            LinkClient.INSTANCE.unloaded(e.getLevel());
            TableClient.INSTANCE.unloaded(e.getLevel());
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent.class, LinkClient::tooltip);
        // each frame, the notch of the beat to come, on the cue's own clock
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre.class, e -> {
            beat.frame();
            LightClient.INSTANCE.frame(e.getPartialTick().getGameTimeDeltaPartialTick(false));
            RecallClient.INSTANCE.frame(e.getPartialTick().getGameTimeDeltaPartialTick(false));
        });
        // 0.7.2 (B-190): carving's frame runs after Heddle's picker, at its stage and partial tick, so each chip is decided on
        // the hover Heddle reports it with (0.7.1 ran it at RenderFrameEvent.Pre, a pass early, and the server refused chips)
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.neoforged.neoforge.client.event.RenderLevelStageEvent.class, e -> {
            if (e.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY) return;
            CarveClient.INSTANCE.frame(e.getPartialTick().getGameTimeDeltaPartialTick(false));
            LinkClient.INSTANCE.frame(e.getPartialTick().getGameTimeDeltaPartialTick(false));
            TableClient.INSTANCE.frame();
            TableInput.INSTANCE.frame();
            beside.world(e);
        });
        // 0.7.0: sneak and scroll on a workpiece sets the chip's size
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.InputEvent.MouseScrollingEvent.class, CarveClient.INSTANCE::scroll);
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> {
            ModLoader.postEventWrapContainerInModOrder(new RegisterStintClientEvent(new RegisterStintClientEvent.Registrar() {
                @Override
                public void stepClient(final ResourceLocation id, final StepClient<?> client) {
                    add(CLIENTS, id, client);
                }

                @Override
                public void live(final ResourceLocation id, final dev.acemagex.stint.api.client.LiveClient<?> client) {
                    add(LIVES, id, client);
                }

                private static <T> void add(final Map<ResourceLocation, T> to, final ResourceLocation id, final T client) {
                    if (fixed) throw new IllegalStateException("Stint's client halves are fixed after RegisterStintClientEvent: " + id);
                    if (to.putIfAbsent(id, client) != null) throw new IllegalStateException("a second client half for " + id);
                }
            }));
            fixed = true;
            LOG.info("Stint: {} client half(s) registered", CLIENTS.size());
        }));
        // /stint client: what this client holds (0.1.0 draws nothing, so this is how a player sees a record reach them and change).
        // The root asks for no permission and runs nothing: the server's /stint, for operators, stays reachable, because a line
        // the client's tree has no word for goes on to the server.
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.client.event.RegisterClientCommandsEvent.class, e -> e.getDispatcher().register(
                net.minecraft.commands.Commands.literal("stint").then(net.minecraft.commands.Commands.literal("client").executes(c -> {
                    final java.util.List<ClientRecord> held = map.all();
                    dev.acemagex.stint.client.pattern.EditorClient.INSTANCE.describe().forEach(l -> c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.literal(l)));
                    TableClient.INSTANCE.describe().forEach(l -> c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.literal(l)));
                    LinkClient.INSTANCE.describe().forEach(l -> c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.literal(l)));
                    c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.translatable("stint.client.count", held.size()));
                    c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.translatable("stint.client.beside", beside.describe()));
                    for (final ClientRecord r : held) {
                        final StringBuilder steps = new StringBuilder();
                        r.steps().forEach(s -> steps.append(' ').append(s.id()).append('=').append(s.state().name().toLowerCase(java.util.Locale.ROOT)));
                        c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.literal(r.identity().asKey() + (r.released() ? " (released)" : "")
                                + " holders " + r.holders().size() + steps + (r.numbers().isEmpty() ? "" : " " + r.numbers())
                                + " web " + ChiselClient.INSTANCE.describe(r.identity().asKey()) + " light " + LightClient.INSTANCE.describe(r.identity().asKey())));
                    }
                    return held.size();
                }))));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            map.clear();
            beside.clear();
            SetPropsClient.INSTANCE.clear();
            beat.clear();
            DriveClient.INSTANCE.clear();
            RecallClient.INSTANCE.clear();
            CarveClient.INSTANCE.clear();
            ToolInHand.INSTANCE.clear();
            TraceClient.INSTANCE.clear();
            ChiselClient.INSTANCE.clear();
            SoundClient.INSTANCE.clear();
            LinkClient.INSTANCE.clear();
            TableClient.INSTANCE.clear();
        });
        // the server forgets what a player holds on a change of dimension, not on a respawn in the same one
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.Clone.class, e -> {
            if (e.getOldPlayer().level().dimension() != e.getNewPlayer().level().dimension()) map.clear();
        });
    }
}
