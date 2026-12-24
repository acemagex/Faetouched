package dev.acemagex.haftandhelm.client;

import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.mend.MendingBenchEntity;
import dev.acemagex.haftandhelm.wear.FlyingHead;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.function.Supplier;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;

/** The client's half: how a bench, a flying head and a tool's marks are drawn, and the numbers an item model may ask of a tool's wear. */
public final class HaftClient {

    private HaftClient() {
    }

    public static void start(final IEventBus modBus, final Wearing wearing, final Supplier<Catalog> catalog, final Supplier<EntityType<FlyingHead>> head,
            final Supplier<BlockEntityType<MendingBenchEntity>> bench) {
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(head.get(), ThrownItemRenderer::new);
            e.registerBlockEntityRenderer(bench.get(), BenchRenderer::new);
        });
        modBus.addListener(ModelEvent.RegisterGeometryLoaders.class, e -> e.register(HaftAndHelm.id("layers"), LayeredItem.LOADER));
        final Catalog[] known = {Catalog.EMPTY};
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            final Catalog now = catalog.get();
            if (now == known[0]) return;
            known[0] = now;
            properties(now, wearing);
        });
    }

    /**
     * {@code haftandhelm:state/<place>} is which state the part there is in, from 0, or -1 on a tool without that place;
     * {@code haftandhelm:mark/<mark>} is how many of that mark the tool bears. The game asks for them by name each time it
     * picks a model, so they may be named as late as this, once the server has said which there are.
     */
    private static void properties(final Catalog catalog, final Wearing wearing) {
        catalog.tools().values().stream().flatMap(t -> t.parts().keySet().stream()).distinct().forEach(place ->
                ItemProperties.registerGeneric(HaftAndHelm.id("state/" + place), (stack, level, who, seed) -> {
                    final Tool tool = catalog.toolOf(stack).orElse(null);
                    return tool == null || !tool.parts().containsKey(place) ? -1 : wearing.wearOf(stack).index(tool, place);
                }));
        catalog.mends().values().stream().flatMap(m -> m.mark().stream()).map(Mend.Mark::id).distinct().forEach(mark ->
                ItemProperties.registerGeneric(HaftAndHelm.id("mark/" + mark), (stack, level, who, seed) -> wearing.wearOf(stack).marks(mark)));
    }
}
