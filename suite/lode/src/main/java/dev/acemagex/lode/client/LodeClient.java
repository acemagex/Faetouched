package dev.acemagex.lode.client;

import dev.acemagex.lode.Lode;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Lode's client entry point (B-173): constructed only on a physical client, as Knack's and Qualia's are, so no class in
 * {@code dev.acemagex.lode.client} is loaded on a dedicated server and common code never names one (rule 4). Loads the
 * held rod's model and draws the rods in first person.
 */
@Mod(value = Lode.MOD_ID, dist = Dist.CLIENT)
public final class LodeClient {

    public LodeClient(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(ModelEvent.RegisterAdditional.class, e -> e.register(RodRenderer.HELD));
        NeoForge.EVENT_BUS.addListener(RenderHandEvent.class, RodRenderer::onRenderHand);
    }
}
