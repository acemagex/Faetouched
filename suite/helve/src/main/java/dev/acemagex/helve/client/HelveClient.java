package dev.acemagex.helve.client;

import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.surface.FanMessages;
import dev.acemagex.helve.surface.SurfaceMessages;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Helve's entry on a player's own computer. */
@Mod(value = Helve.MOD_ID, dist = Dist.CLIENT)
public final class HelveClient {

    public HelveClient(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        final ClientSurfaces surfaces = new ClientSurfaces();
        final ClientFan fan = new ClientFan();
        final Looking looking = new Looking(surfaces, fan::isOpen);
        final WordsDraw words = new WordsDraw(surfaces, looking, fan);
        FanMessages.onShow = fan::show;
        FanMessages.onGone = fan::gone;
        SurfaceMessages.onShow = surfaces::show;
        SurfaceMessages.onGone = surfaces::gone;
        SurfaceMessages.onLooks = looking::told;
        SurfaceMessages.onHolding = looking::holding;
        SurfaceMessages.onAims = looking::aims;
        SurfaceMessages.onFlew = surfaces::flew;
        modBus.addListener(RegisterHeddleClientEvent.class, e -> e.scene(Helve.SCENE, new SceneListener() {
            @Override
            public void picked(final ClientPick pick) {
                looking.clicked(pick);
            }
        }));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, "words"), words::screen));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            fan.tick();
            looking.tick();
            surfaces.place(looking);
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, words::world);
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, e -> {
            if (e.getLevel() instanceof ClientLevel l) surfaces.unloaded(l, e.getChunk().getPos());
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof ClientLevel l) surfaces.closed(l);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            surfaces.clear();
            fan.clear();
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, InputEvent.InteractionKeyMappingTriggered.class, fan::clicked);
    }
}
