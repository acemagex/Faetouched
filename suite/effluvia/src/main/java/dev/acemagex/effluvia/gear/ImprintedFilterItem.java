package dev.acemagex.effluvia.gear;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A filter for one gas, which its tooltip names. */
public final class ImprintedFilterItem extends Item {

    public ImprintedFilterItem(final Item.Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final ResourceLocation fluid = stack.get(GearTypes.FILTERS);
        if (fluid != null) {
            lines.add(Component.translatable("effluvia.filter.lets_through", BuiltInRegistries.FLUID.get(fluid).getFluidType().getDescription()));
        }
    }
}
