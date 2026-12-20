package dev.acemagex.qualia.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.look.Recolouring;
import dev.acemagex.qualia.mixin.MixinSwitch;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.slf4j.Logger;

/**
 * Qualia's client entry point (0.6.0, api-sketch-0.6.md section 1): constructed only on a physical client, so no class
 * in {@code dev.acemagex.qualia.client} is ever loaded on a dedicated server. Registers the client config, the look
 * files' reload listener, the layer, the hooks and {@code /qualia look}, and hands common code the client's level.
 */
@Mod(value = Qualia.MOD_ID, dist = Dist.CLIENT)
public final class QualiaClient {

    public QualiaClient(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, MixinSwitch.FILE);
        // Every listener goes through guard(): a throw from a mod-bus listener leaves the mod state broken for every
        // mod after it (FML then refuses their events), and one from a game-bus listener can crash the game. A failure
        // is logged once per listener and the game goes on without that piece of the look.
        modBus.addListener(ModConfigEvent.Loading.class, e -> guard("config loading", () -> {
            if (e.getConfig().getSpec() == ClientConfig.SPEC) ClientConfig.refresh();
        }));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> guard("config reloading", () -> {
            if (e.getConfig().getSpec() == ClientConfig.SPEC) ClientConfig.refresh();
        }));
        modBus.addListener(RegisterClientReloadListenersEvent.class, e -> guard("the look files' reload listener", () -> e.registerReloadListener(new LookLoader())));
        modBus.addListener(EntityRenderersEvent.AddLayers.class, e -> guard("the look layer", () -> addLayers(e)));
        // Common code reads the client's level through a holder it defines (the tooltip's formula, section 9).
        modBus.addListener(FMLClientSetupEvent.class, e -> guard("the client level holder", () -> Qualia.core().effects().setClientLevel(QualiaClient::level)));
        // Qualia.recoloured (the read-only script object, common code) reaches the recolour cache the same way (section 18 d).
        Recolouring.set(RecolourTextures::forScript);

        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> guard("the client tick", () -> ClientLook.tick(Minecraft.getInstance())));
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> guard("the frame start", ClientLook::frame));
        NeoForge.EVENT_BUS.addListener(RenderNameTagEvent.class, e -> guard("the name tag", () -> ClientLook.onNameTag(e)));
        NeoForge.EVENT_BUS.addListener(GatherSkippedAttributeTooltipsEvent.class, e -> guard("the tooltip skips", () -> ClientLook.onSkips(e)));
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> guard("/qualia look", () -> LookCommand.register(e.getDispatcher())));
        NeoForge.EVENT_BUS.addListener(TagsUpdatedEvent.class, e -> guard("the tags update", () -> {
            if (e.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) ClientLook.tagsChanged();
        }));
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> guard("leaving a world", ClientLook::loggedOut));
    }

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    /**
     * Runs one listener's work; a throw goes no further. The first throw of each kind is logged with its trace; a
     * listener that runs again (the tick, the frame) tries again each time, and further throws of the same kind are
     * not logged again, so a lasting failure leaves one line in the log.
     */
    static void guard(final String what, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError e) {
            if (FAILED.add(what)) LOG.error("Qualia: {} failed (logged the first time only; it is tried again where it runs again); the game goes on without it", what, e);
        }
    }

    private static Optional<Level> level() {
        final Minecraft mc = Minecraft.getInstance();
        return mc == null ? Optional.empty() : Optional.ofNullable(mc.level);
    }

    /** Qualia's layer on every entity type's living renderer and every player skin's (section 5). */
    private static void addLayers(final EntityRenderersEvent.AddLayers e) {
        // one renderer that refuses the layer does not stop the others
        // one key for every renderer: a failure common to all of them (Qualia's layer class failing to load) logs once, not
        // once per entity type
        for (final EntityType<?> type : e.getEntityTypes()) guard("the look layer on a renderer", () -> addLayer(e.getRenderer(type)));
        for (final PlayerSkin.Model skin : e.getSkins()) guard("the look layer on a player skin", () -> addLayer(e.getSkin(skin)));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addLayer(final EntityRenderer<?> renderer) {
        if (renderer instanceof LivingEntityRenderer living) living.addLayer(new QualiaLayer(living));
    }
}
