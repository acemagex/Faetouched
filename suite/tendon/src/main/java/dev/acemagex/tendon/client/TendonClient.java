package dev.acemagex.tendon.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.tendon.Tendon;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Tendon's client half. A drawing library is reached through a hook: a class named in {@code META-INF/tendon/hooks.properties},
 * loaded by that name only when its mod is present, and handed {@link Creatures}. Internal.
 */
@Mod(value = Tendon.MOD_ID, dist = Dist.CLIENT)
public final class TendonClient {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    static final String HOOKS = "META-INF/tendon/hooks.properties";

    public TendonClient(final IEventBus modBus, final ModContainer container) {
        final Creatures creatures = new Creatures();
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, ClientConfig.FILE);
        modBus.addListener(ModConfigEvent.Loading.class, e -> config(e));
        modBus.addListener(ModConfigEvent.Reloading.class, e -> config(e));
        modBus.addListener(RegisterClientReloadListenersEvent.class, e -> e.registerReloadListener(creatures));
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> TendonCommand.register(e.getDispatcher(), creatures));
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> creatures.frame());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> creatures.forget());
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, e -> {
            if (TendonCommand.show && ClientConfig.on()) guard("the debug drawing", () -> DebugDraw.render(e, creatures));
        });
        hooks(creatures);
    }

    private static void config(final ModConfigEvent e) {
        if (e.getConfig().getSpec() == ClientConfig.SPEC) ClientConfig.refresh();
    }

    private static void hooks(final Creatures creatures) {
        final Properties p = new Properties();
        try (InputStream in = TendonClient.class.getClassLoader().getResourceAsStream(HOOKS)) {
            if (in != null) p.load(in);
        } catch (final IOException | RuntimeException e) {
            LOG.error("Tendon: reading {} failed; no creature is fitted", HOOKS, e);
        }
        for (final String mod : p.stringPropertyNames()) {
            if (!ModList.get().isLoaded(mod)) continue;
            try {
                @SuppressWarnings("unchecked")
                final Consumer<Creatures> hook = (Consumer<Creatures>) Class.forName(p.getProperty(mod), true, TendonClient.class.getClassLoader()).getDeclaredConstructor().newInstance();
                hook.accept(creatures);
                LOG.info("Tendon: {} creatures can be fitted", mod);
            } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
                LOG.error("Tendon: the {} hook did not load; its creatures are drawn without Tendon", mod, e);
            }
        }
    }

    /** Runs a piece of drawing; a throw goes no further and is logged once for each kind. */
    public static void guard(final String what, final Runnable work) {
        try {
            work.run();
        } catch (final RuntimeException | LinkageError e) {
            if (FAILED.add(what + e.getClass().getName())) LOG.error("Tendon: {} failed", what, e);
        }
    }
}
