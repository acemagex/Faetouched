package dev.acemagex.stint.client.golem;

import dev.acemagex.stint.golem.GolemThings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** How a golem is drawn. */
public final class GolemClient {

    private GolemClient() {
    }

    /** The one line {@code StintClient} calls. */
    public static void register(final IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> e.registerEntityRenderer(GolemThings.GOLEM.get(), GolemRenderer::new));
    }
}
