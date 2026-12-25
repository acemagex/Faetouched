package dev.acemagex.cotter.grade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * All that went into a thing so far. As the component {@code cotter:went_in} it stays on the in-between item of a sequenced
 * assembly, which Create makes anew at every step. Two are equal by what they hold, or no two such items would ever stack.
 */
public record WentIn(List<ItemStack> items, List<FluidStack> fluids) {

    public static final Codec<WentIn> CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(WentIn::items),
            FluidStack.CODEC.listOf().optionalFieldOf("fluids", List.of()).forGetter(WentIn::fluids)
    ).apply(i, WentIn::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, WentIn> STREAM = StreamCodec.composite(
            ItemStack.LIST_STREAM_CODEC, WentIn::items,
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), WentIn::fluids,
            WentIn::new);
    static final WentIn NOTHING = new WentIn(List.of(), List.of());

    public WentIn {
        items = List.copyOf(items);
        fluids = List.copyOf(fluids);
    }

    static WentIn item(final ItemStack one) {
        return NOTHING.and(List.of(one), List.of());
    }

    static WentIn fluid(final FluidStack some) {
        return NOTHING.and(List.of(), List.of(some));
    }

    WentIn and(final WentIn more) {
        return and(more.items, more.fluids);
    }

    /** With these too, as copies; the same thing twice is one stack, as far as a stack goes. */
    WentIn and(final List<ItemStack> moreItems, final List<FluidStack> moreFluids) {
        final List<ItemStack> allItems = new ArrayList<>(items);
        for (final ItemStack more : moreItems) {
            int left = more.getCount();
            for (int i = 0; i < allItems.size() && left > 0; i++) {
                final ItemStack there = allItems.get(i);
                if (!ItemStack.isSameItemSameComponents(there, more)) continue;
                final int moved = Math.min(left, there.getMaxStackSize() - there.getCount());
                if (moved <= 0) continue;
                allItems.set(i, there.copyWithCount(there.getCount() + moved));
                left -= moved;
            }
            if (left > 0) allItems.add(more.copyWithCount(left));
        }
        final List<FluidStack> allFluids = new ArrayList<>(fluids);
        for (final FluidStack more : moreFluids) {
            if (more.isEmpty()) continue;
            int at = 0;
            while (at < allFluids.size() && !FluidStack.isSameFluidSameComponents(allFluids.get(at), more)) at++;
            if (at == allFluids.size()) allFluids.add(more.copy());
            else allFluids.set(at, more.copyWithAmount(allFluids.get(at).getAmount() + more.getAmount()));
        }
        return new WentIn(allItems, allFluids);
    }

    @Override
    public boolean equals(final Object other) {
        return other instanceof WentIn w && Notices.same(items, fluids, w.items, w.fluids);
    }

    @Override
    public int hashCode() {
        int hash = ItemStack.hashStackList(items);
        for (final FluidStack f : fluids) hash = 31 * hash + FluidStack.hashFluidAndComponents(f);
        return hash;
    }
}
