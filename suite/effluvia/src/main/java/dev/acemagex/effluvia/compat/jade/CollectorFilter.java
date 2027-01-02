package dev.acemagex.effluvia.compat.jade;

import dev.acemagex.effluvia.gear.CollectorEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** The gas a collector's filter lets through. What its tank holds, Jade shows of itself. */
final class CollectorFilter implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    static final CollectorFilter INSTANCE = new CollectorFilter();

    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("effluvia", "collector_filter");
    /** In the tag all of Jade's plugins share. */
    private static final String KEY = UID.toString();

    private CollectorFilter() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    @Override
    public void appendServerData(final CompoundTag data, final BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof final CollectorEntity collector && collector.letsThrough() != null) {
            data.putString(KEY, collector.letsThrough().toString());
        }
    }

    @Override
    public void appendTooltip(final ITooltip tooltip, final BlockAccessor accessor, final IPluginConfig config) {
        final ResourceLocation id = ResourceLocation.tryParse(accessor.getServerData().getString(KEY));
        final Fluid fluid = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.get(id);
        if (fluid != Fluids.EMPTY) {
            tooltip.add(Component.translatable("effluvia.filter.lets_through", fluid.getFluidType().getDescription()));
        }
    }
}
