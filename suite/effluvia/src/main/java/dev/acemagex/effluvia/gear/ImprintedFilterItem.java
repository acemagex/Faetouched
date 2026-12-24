package dev.acemagex.effluvia.gear;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.LevelReader;

/** A filter for one gas, which its tooltip names. */
public final class ImprintedFilterItem extends Item {

    public ImprintedFilterItem(final Item.Properties properties) {
        super(properties);
    }

    /** So that it goes into a collector whether or not its holder sneaks. */
    @Override
    public boolean doesSneakBypassUse(final ItemStack stack, final LevelReader level, final BlockPos pos, final Player player) {
        return level.getBlockState(pos).getBlock() instanceof CollectorBlock;
    }

    @Override
    public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final ResourceLocation fluid = stack.get(GearTypes.FILTERS);
        if (fluid != null) {
            lines.add(Component.translatable("effluvia.filter.lets_through", BuiltInRegistries.FLUID.get(fluid).getFluidType().getDescription()));
        }
    }
}
