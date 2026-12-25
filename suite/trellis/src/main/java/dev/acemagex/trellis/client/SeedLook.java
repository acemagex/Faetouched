package dev.acemagex.trellis.client;

import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * A seed in the colour of its species' placeholder plant, and in one of as many shapes: one item is every species' seed, so
 * its one model file could not tell them apart. The first layer of a model takes the colour, any other keeps its own.
 */
final class SeedLook {

    /** What the item's model chooses the shape by: the place in {@link Looks#HEADS}, as a part of all. */
    static final ResourceLocation SHAPE = Trellis.id("shape");

    private SeedLook() {
    }

    static void register(final IEventBus modBus) {
        modBus.addListener(RegisterColorHandlersEvent.Item.class, e -> e.register(
                (stack, layer) -> layer == 0 ? 0xFF000000 | TileModels.colour(SeedItem.species(stack)) : -1, TrellisRegistry.SEED.get()));
        modBus.addListener(FMLClientSetupEvent.class, e -> e.enqueueWork(() -> ItemProperties.register(TrellisRegistry.SEED.get(), SHAPE,
                (stack, level, holder, seed) -> part(TileModels.shape(SeedItem.species(stack))))));
    }

    static float part(final int shape) {
        return (float) shape / Looks.HEADS.size();
    }
}
