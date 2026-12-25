package dev.acemagex.cantrip.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.api.item.StaffItem;
import dev.acemagex.cantrip.cast.Messages;
import dev.acemagex.cantrip.client.station.StationScreen;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.station.Stations;
import dev.acemagex.cantrip.world.CantripEntities;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.heddle.api.client.RegisterHeddleClientEvent;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.slf4j.Logger;

/**
 * Cantrip's client half, constructed only on a physical client, so no class of this package is ever loaded on a dedicated
 * server [contract 3.3, 3.7]. Every listener goes through {@link #guard}: a throw is logged once and the game goes on.
 */
@Mod(value = Cantrip.MOD_ID, dist = Dist.CLIENT)
public final class CantripClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    public CantripClient(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, "cantrip-client.toml");
        modBus.addListener(RegisterKeyMappingsEvent.class, e -> guard("the keys", () -> CastKeys.register(e)));
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            // Never skipped: the game stops where an entity type has no renderer.
            e.registerEntityRenderer(CantripEntities.BOLT.get(), BoltRenderer::new);
            e.registerEntityRenderer(CantripEntities.ZONE.get(), NoopRenderer::new);
            e.registerEntityRenderer(CantripEntities.POOL.get(), NoopRenderer::new);
            e.registerEntityRenderer(CantripEntities.WIND_UP.get(), NoopRenderer::new);
        });
        modBus.addListener(RegisterGuiLayersEvent.class, e -> guard("the staff on the HUD", () -> e.registerAbove(VanillaGuiLayers.HOTBAR, Cantrip.id("staff"), StaffHud::render)));
        modBus.addListener(RegisterClientReloadListenersEvent.class, e -> guard("the icons' reload", () -> e.registerReloadListener((ResourceManagerReloadListener) m -> {
            StaffHud.forgetIcons();
            StationScreen.forgetIcons();
        })));
        modBus.addListener(RegisterClientExtensionsEvent.class, e -> guard("the staff in the hand", () -> {
            final Item[] staves = BuiltInRegistries.ITEM.stream().filter(i -> i instanceof StaffItem).toArray(Item[]::new);
            if (staves.length > 0) e.registerItem(new StaffHold(), staves);
        }));

        CantripItems.clientUse((player, hand, stack) -> CastClient.use(player, hand, stack));
        CantripItems.looking(() -> java.util.Optional.ofNullable(mc().player));
        Messages.client(new CastClient.Told());
        Shows.client((of, cue, hues, scale, ticks) -> guard("a spell's own look", () -> Follows.follow(of, cue, hues, scale, ticks)), Ghosts::covers);
        Stations.client(StationScreen::root, StationScreen::told);
        CantripItems.reading(() -> guard("opening the codex", StationScreen::read));
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, e -> guard("a curio's tooltip", () -> CurioTips.add(e)));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> StationScreen.loggedOut());

        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> guard("a key", () -> CastKeys.key(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseButton.Post.class, e -> guard("a button", () -> CastKeys.button(e)));
        modBus.addListener(RegisterHeddleClientEvent.class, e -> guard("the bar of a held spell", () -> HeldSpell.register(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> guard("a use while a spell is held", () -> HeldSpell.use(e)));
        NeoForge.EVENT_BUS.addListener(MovementInputUpdateEvent.class, e -> guard("walking while a spell is held", () -> HeldSpell.walk(e)));
        NeoForge.EVENT_BUS.addListener(InputEvent.MouseScrollingEvent.class, e -> guard("the wheel", () -> CastKeys.wheel(e)));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("the client tick", CastClient::tick));
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> guard("the frame's end", TimingCommand::frame));
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/cantrip timing", () -> TimingCommand.register(e.getDispatcher())));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> guard("leaving a world", CastClient::loggedOut));
    }

    static void guard(final String what, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError e) {
            if (FAILED.add(what)) LOG.error("Cantrip: {} failed (logged the first time only; it is tried again where it runs again); the game goes on without it", what, e);
        }
    }

    static Minecraft mc() {
        return Minecraft.getInstance();
    }
}
