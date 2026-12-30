package dev.acemagex.haftandhelm.client;

import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.data.Catalog;
import dev.acemagex.haftandhelm.data.Mend;
import dev.acemagex.haftandhelm.data.Piece;
import dev.acemagex.haftandhelm.data.Tool;
import dev.acemagex.haftandhelm.make.Making;
import dev.acemagex.haftandhelm.mend.MendingBenchEntity;
import dev.acemagex.haftandhelm.wear.FlyingHead;
import dev.acemagex.haftandhelm.wear.Wearing;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** The client's half: how a bench, a flying head and a tool's marks are drawn, and the numbers an item model may ask of a tool's wear. */
public final class HaftClient {

    private HaftClient() {
    }

    public static void start(final IEventBus modBus, final Wearing wearing, final Making making, final Supplier<Catalog> catalog, final Supplier<EntityType<FlyingHead>> head,
            final Supplier<BlockEntityType<MendingBenchEntity>> bench) {
        wearing.clientLevel(() -> Minecraft.getInstance().level);
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, e -> {
            final List<Component> lines = new ArrayList<>(wearing.pieceLines(e.getItemStack()));
            if (making.bears(e.getItemStack())) lines.add(Component.translatable("haftandhelm.make.bears").withStyle(ChatFormatting.DARK_GRAY));
            e.getToolTip().addAll(Math.min(1, e.getToolTip().size()), lines);              // another mod may have emptied it
        });
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, e -> {
            e.registerEntityRenderer(head.get(), ThrownItemRenderer::new);
            e.registerBlockEntityRenderer(bench.get(), BenchRenderer::new);
        });
        // what the server has said, once its states can be asked for by name; a look picked sooner would be kept, and wrong
        final Catalog[] known = {Catalog.EMPTY};
        modBus.addListener(ModelEvent.RegisterGeometryLoaders.class, e -> {
            e.register(HaftAndHelm.id("layers"), LayeredItem.LOADER);
            e.register(HaftAndHelm.id("pieces"), PiecesItem.loader(new PiecesItem.Asked(wearing, making, () -> known[0])));
        });
        modBus.addListener(ModelEvent.RegisterAdditional.class, e -> PiecesItem.looks(Minecraft.getInstance().getResourceManager()).forEach(e::register));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            final Catalog now = catalog.get();
            if (now == known[0]) return;
            properties(now, wearing);
            known[0] = now;
        });
    }

    /**
     * {@code haftandhelm:state/<place>} is which state the part there is in, from 0, on a tool or on a loose piece, or -1 where
     * there is no such part; {@code haftandhelm:mark/<mark>} is how many of that mark it bears. The game asks for them by name
     * each time it picks a model, so they may be named as late as this, once the server has said which there are.
     */
    private static void properties(final Catalog catalog, final Wearing wearing) {
        Stream.concat(catalog.tools().values().stream().map(Tool::parts), catalog.pieces().values().stream().map(Piece::parts)).flatMap(parts -> parts.keySet().stream()).distinct().forEach(place ->
                ItemProperties.registerGeneric(HaftAndHelm.id("state/" + place), (stack, level, who, seed) -> wearing.stateAt(stack, catalog, place)));
        catalog.mends().values().stream().flatMap(m -> m.mark().stream()).map(Mend.Mark::id).distinct().forEach(mark ->
                ItemProperties.registerGeneric(HaftAndHelm.id("mark/" + mark), (stack, level, who, seed) -> wearing.wearOf(stack).marks(mark)));
    }
}
