package dev.acemagex.helve;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.surface.FanMessages;
import dev.acemagex.helve.surface.FanService;
import dev.acemagex.helve.surface.SurfaceMessages;
import dev.acemagex.helve.surface.SurfaceService;
import net.minecraft.resources.ResourceLocation;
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
    /** The ID Heddle knows all of Helve's scenes by. */
    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath(MOD_ID, "surfaces");
    /** Its own, so that a surface Heddle can't draw doesn't hide every fan, nor a fan every surface. */
    public static final ResourceLocation FAN = ResourceLocation.fromNamespaceAndPath(MOD_ID, "fan");
    /** The sheet with a part's page. */
    public static final ResourceLocation PAGE = ResourceLocation.fromNamespaceAndPath(MOD_ID, "page");
    private static final Logger LOG = LogUtils.getLogger();

    public Helve(final IEventBus modBus, final ModContainer container) {
        HelveApi.install(SurfaceService.INSTANCE, FanService.INSTANCE);
        modBus.addListener(RegisterPayloadHandlersEvent.class, SurfaceMessages::register);
        modBus.addListener(RegisterPayloadHandlersEvent.class, FanMessages::register);
        // Heddle wants a handler for every scene that is picked. This one does nothing: a press comes in Helve's own message, which says what was seen.
        modBus.addListener(RegisterHeddleEvent.class, e -> e.pickHandler(SCENE, new PickHandler() {
            @Override
            public void picked(final PickEvent event) {
            }
        }));
        SurfaceService.INSTANCE.listen(NeoForge.EVENT_BUS);
        FanService.INSTANCE.listen(NeoForge.EVENT_BUS);
        LOG.info("Helve {} loaded", container.getModInfo().getVersion());
    }
}
