package dev.acemagex.helve;

import com.mojang.logging.LogUtils;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.surface.SurfaceMessages;
import dev.acemagex.helve.surface.SurfaceService;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

/** Helve's entry on both sides. */
@Mod(Helve.MOD_ID)
public final class Helve {

    public static final String MOD_ID = "helve";
    private static final Logger LOG = LogUtils.getLogger();

    public Helve(final IEventBus modBus, final ModContainer container) {
        HelveApi.install(SurfaceService.INSTANCE);
        modBus.addListener(RegisterPayloadHandlersEvent.class, SurfaceMessages::register);
        SurfaceService.INSTANCE.listen(NeoForge.EVENT_BUS);
        LOG.info("Helve {} loaded", container.getModInfo().getVersion());
    }
}
