package dev.acemagex.rote.client;

import dev.acemagex.rote.Rote;
import dev.acemagex.rote.RoteThings;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Rote's client half: how a golem is drawn. */
@Mod(value = Rote.MOD_ID, dist = Dist.CLIENT)
public final class RoteClient {

    public RoteClient(final IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(RoteThings.GOLEM.get(), GolemRenderer::new));
    }
}
