package dev.acemagex.cantrip.station;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Clearable;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What lies in a workstation: the staff on the bench, one to compare it with, and raw gems. It offers them to nobody but the
 *  screen: no hopper or pipe reaches them. */
public final class StationEntity extends BlockEntity implements Clearable {

    public static final int BENCH = 0;
    public static final int COMPARE = 1;
    public static final int RAW = 2;
    static final int SIZE = 3;

    private final SimpleContainer stacks = new SimpleContainer(SIZE);

    public StationEntity(final BlockPos pos, final BlockState state) {
        super(Stations.ENTITY.get(), pos, state);
        stacks.addListener(c -> setChanged());
    }

    public SimpleContainer stacks() {
        return stacks;
    }

    /** What lay in one when it was saved, place by place, for the stand that takes its place. */
    public static List<ItemStack> saved(final CompoundTag tag, final HolderLookup.Provider registries) {
        final NonNullList<ItemStack> out = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, out, registries);
        return out;
    }

    /** A command that puts another block here, or moves this one, empties it first: without this, what lay in a moved one would be there twice. */
    @Override
    public void clearContent() {
        stacks.clearContent();
    }

    void drop(final Level level) {
        Containers.dropContents(level, getBlockPos(), stacks);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, stacks.getItems(), registries);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        stacks.getItems().clear();                                                        // an empty slot is not written, so none is read
        ContainerHelper.loadAllItems(tag, stacks.getItems(), registries);
    }
}
