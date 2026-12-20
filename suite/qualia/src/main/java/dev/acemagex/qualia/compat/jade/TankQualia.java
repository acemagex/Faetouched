package dev.acemagex.qualia.compat.jade;

import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.display.Tanks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.config.IPluginConfig;

/**
 * A block's tanks' qualia in Jade, as lines of their own after Jade's tank bars. The server half reads the block's
 * fluid handler and sends the fluids that carry qualia under {@link #KEY}; the client half draws the formatter's lines
 * for them ({@link Tanks}, the same lines {@code /qualia lines block} gives). Its uid is its on/off switch in Jade's
 * plugin settings.
 */
public final class TankQualia implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {

    static final TankQualia INSTANCE = new TankQualia();
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath("qualia", "tank_qualia");
    /** The key in Jade's shared server data tag. */
    static final String KEY = "qualia:tanks";

    private TankQualia() {
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    /** After Jade's own fluid block, which sits at BODY + 1000. */
    @Override
    public int getDefaultPriority() {
        return TooltipPosition.BODY + 1001;
    }

    @Override
    public boolean shouldRequestData(final BlockAccessor accessor) {
        return accessor.getBlockEntity() != null;
    }

    @Override
    public void appendServerData(final CompoundTag data, final BlockAccessor accessor) {
        final List<FluidStack> graded = Tanks.graded(Qualia.core(), accessor.getLevel(), accessor.getPosition());
        if (graded.isEmpty()) return;
        final ListTag list = new ListTag();
        for (final FluidStack f : graded) FluidStack.OPTIONAL_CODEC.encodeStart(accessor.nbtOps(), f).result().ifPresent(list::add);
        if (!list.isEmpty()) data.put(KEY, list);
    }

    @Override
    public void appendTooltip(final ITooltip tooltip, final BlockAccessor accessor, final IPluginConfig config) {
        final CompoundTag data = accessor.getServerData();
        if (!data.contains(KEY, Tag.TAG_LIST)) return;
        final List<FluidStack> fluids = new ArrayList<>();
        for (final Tag t : data.getList(KEY, Tag.TAG_COMPOUND)) {
            FluidStack.OPTIONAL_CODEC.parse(accessor.nbtOps(), t).result().filter(f -> !f.isEmpty()).ifPresent(fluids::add);
        }
        for (final Component line : Tanks.lines(Qualia.core(), accessor.getLevel(), fluids)) tooltip.add(line);
    }
}
