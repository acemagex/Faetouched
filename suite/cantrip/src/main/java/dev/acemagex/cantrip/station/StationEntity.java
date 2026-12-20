package dev.acemagex.cantrip.station;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What lies in a workstation: the staff on the bench, one to compare it with, and raw gems. It offers them to nobody but the
 *  screen: no hopper or pipe reaches them. */
public final class StationEntity extends BlockEntity {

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
