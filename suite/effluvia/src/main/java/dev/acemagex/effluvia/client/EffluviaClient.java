package dev.acemagex.effluvia.client;

import dev.acemagex.effluvia.Effluvia;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.gear.GearTypes;
import java.util.List;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Draws every cloud block translucent and in its gas's colour, whoever registered it, and tints the view from inside one. */
@Mod(value = Effluvia.MOD_ID, dist = Dist.CLIENT)
public final class EffluviaClient {

    public EffluviaClient(final IEventBus modBus) {
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(EffluviaClient::translucent));
        modBus.addListener(RegisterColorHandlersEvent.Block.class, EffluviaClient::colours);
        modBus.addListener(RegisterMenuScreensEvent.class, e -> e.register(GearTypes.COLLECTOR_MENU.get(), CollectorScreen::new));
        final GasViewDraw view = new GasViewDraw();
        modBus.addListener(TextureAtlasStitchedEvent.class, e -> view.forget());
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, e -> view.frame());
        // Early, so that what others draw in front of the finished level stays clear, such as Heddle's scenes.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RenderLevelStageEvent.class, view::render);
    }

    private static List<CloudBlock> clouds() {
        return BuiltInRegistries.BLOCK.stream().filter(CloudBlock.class::isInstance).map(CloudBlock.class::cast).toList();
    }

    // Deprecated in favour of a render type in each model file, but the models are the pack's and shared with other blocks.
    @SuppressWarnings("deprecation")
    private static void translucent() {
        clouds().forEach(c -> ItemBlockRenderTypes.setRenderLayer(c, RenderType.translucent()));
    }

    private static void colours(final RegisterColorHandlersEvent.Block event) {
        for (final CloudBlock c : clouds()) {
            event.register((state, level, pos, index) -> index == 0 ? 0xFF000000 | c.look().tint() : -1, c);
        }
    }
}
