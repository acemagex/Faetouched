package dev.acemagex.helve.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.helve.Helve;
import dev.acemagex.helve.api.client.HelveClientApi;
import dev.acemagex.helve.surface.FanMessages;
import dev.acemagex.helve.surface.SurfaceMessages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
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
        HelveClientApi.install(fan::isOpen, fan::pressTaken);
        final PageDraw page = new PageDraw(surfaces, looking);
        final Closer closer = new Closer(looking, fan::isOpen, page::aimed);
        final WordsDraw words = new WordsDraw(surfaces, looking, fan);
        FanMessages.onShow = fan::show;
        FanMessages.onGone = fan::gone;
        SurfaceMessages.onShow = surfaces::show;
        SurfaceMessages.onGone = surfaces::gone;
        SurfaceMessages.onLooks = looking::told;
        SurfaceMessages.onPages = looking::paged;
        SurfaceMessages.onHolding = looking::holding;
        SurfaceMessages.onAims = looking::aims;
        SurfaceMessages.onFlew = surfaces::flew;
        modBus.addListener(RegisterHeddleClientEvent.class, e -> {
            e.scene(Helve.SCENE, new SceneListener() {
                @Override
                public void picked(final ClientPick pick) {
                    looking.clicked(pick);
                }
            });
            e.scene(Helve.FAN, new SceneListener() {
            });
            e.scene(Helve.PAGE, new SceneListener() {
            });
        });
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> e.register(closer.key()));
        modBus.addListener(RegisterGuiLayersEvent.class, e -> e.registerAboveAll(ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, "words"), (g, delta) -> {
            page.screen(g);
            words.screen(g, delta);
        }));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            fan.tick();
            looking.tick(page.aimed());
            closer.tick();
            page.tick();
            surfaces.place(looking);
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, words::world);
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> closer.frame());
        NeoForge.EVENT_BUS.addListener(ViewportEvent.ComputeFov.class, closer::fov);
        NeoForge.EVENT_BUS.addListener(CalculatePlayerTurnEvent.class, closer::turn);
        NeoForge.EVENT_BUS.addListener(ChunkEvent.Unload.class, e -> {
            if (e.getLevel() instanceof ClientLevel l) surfaces.unloaded(l, e.getChunk().getPos());
        });
        NeoForge.EVENT_BUS.addListener(LevelEvent.Unload.class, e -> {
            if (e.getLevel() instanceof ClientLevel l) surfaces.closed(l);
        });
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            closer.off();
            page.away();
            surfaces.clear();
            fan.clear();
        });
        // Another server behind the same connection counts its fans anew, and no logging out is said.
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, e -> {
            surfaces.clear();
            fan.clear();
        });
        // After a respawn the server tells of every chunk anew, but not of what went meanwhile.
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.Clone.class, e -> {
            if (e.getNewPlayer().level() instanceof ClientLevel l) surfaces.closed(l);
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Pre.class, e -> {
            closer.pressed(InputConstants.Type.MOUSE.getOrCreate(e.getButton()), e.getAction());
            if (Minecraft.getInstance().options.keyAttack.matchesMouse(e.getButton())) fan.attack(e.getAction());
            if (Minecraft.getInstance().options.keyUse.matchesMouse(e.getButton())) fan.pressed(e.getAction());
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            closer.pressed(InputConstants.getKey(e.getKey(), e.getScanCode()), e.getAction());
            if (Minecraft.getInstance().options.keyAttack.matches(e.getKey(), e.getScanCode())) fan.attack(e.getAction());
            if (Minecraft.getInstance().options.keyUse.matches(e.getKey(), e.getScanCode())) fan.pressed(e.getAction());
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseScrollingEvent.class, page::scrolled);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, InputEvent.InteractionKeyMappingTriggered.class, fan::clicked);
        // A click on a part comes from Heddle, which keeps it from the game; this is one on the block beside them.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, InputEvent.InteractionKeyMappingTriggered.class, e -> {
            if (e.isUseItem() || e.isAttack()) looking.clickedBeside();
        });
    }
}
