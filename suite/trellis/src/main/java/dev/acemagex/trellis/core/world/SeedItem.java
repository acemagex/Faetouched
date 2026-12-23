package dev.acemagex.trellis.core.world;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** {@code trellis:seed}: one item for every species, its species a data component (species are data, C17). */
public final class SeedItem extends Item {

    public SeedItem(final Properties p) {
        super(p);
    }

    public static ItemStack of(final String species, final int count) {
        final ItemStack s = new ItemStack(TrellisRegistry.SEED.get(), count);
        s.set(TrellisRegistry.SPECIES.get(), species);
        return s;
    }

    public static String species(final ItemStack s) {
        final String sp = s.get(TrellisRegistry.SPECIES.get());
        return sp == null ? "" : sp;
    }

    @Override
    public Component getName(final ItemStack stack) {
        final String sp = species(stack);
        return sp.isEmpty() ? super.getName(stack) : Component.translatable("item.trellis.seed.of", Names.species(sp));
    }
}
