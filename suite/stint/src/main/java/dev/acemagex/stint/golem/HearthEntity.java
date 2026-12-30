package dev.acemagex.stint.golem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A hearth's fuel and fire. It burns while it is lit, whoever works by it or nobody; where its land is not loaded it does not. */
public final class HearthEntity extends BlockEntity {

    private ItemStack fuel = ItemStack.EMPTY;
    private int left;
    /** Put out by hand: it keeps what it has. */
    private boolean out;

    public HearthEntity(final BlockPos pos, final BlockState state) {
        super(GolemThings.HEARTH_ENTITY.get(), pos, state);
    }

    public ItemStack fuel() {
        return fuel;
    }

    private Fire fire() {
        return new Fire(left, fuel.getCount());
    }

    public boolean lit() {
        return !out && !fire().cold();
    }

    /** The ticks something burns for; nothing for what leaves a rest behind, such as a bucket. */
    public static int worth(final ItemStack stack) {
        return stack.isEmpty() || stack.hasCraftingRemainingItem() ? 0 : stack.getBurnTime(RecipeType.SMELTING);
    }

    /** Lays fuel in and wakes the fire; how much of it was taken. */
    int lay(final ItemStack stack) {
        if (worth(stack) <= 0 || !fuel.isEmpty() && !ItemStack.isSameItemSameComponents(fuel, stack)) return 0;
        final int goes = Math.min(stack.getCount(), stack.getMaxStackSize() - fuel.getCount());
        if (goes <= 0) return 0;
        fuel = stack.copyWithCount(fuel.getCount() + goes);
        out = false;
        changed();
        return goes;
    }

    /** Puts it out, or wakes what still lies in it; whether it burns now. */
    boolean turn() {
        out = !out;
        changed();
        return lit();
    }

    /** A tick of burning. Not at the edge of the loaded land, where no golem moves either. */
    static void burn(final Level level, final BlockPos at, final BlockState state, final HearthEntity hearth) {
        if (!hearth.lit() || !Switch.on(level) || !((ServerLevel) level).isPositionEntityTicking(at)) return;
        final Fire after = hearth.fire().burnt(worth(hearth.fuel));
        hearth.left = after.left();
        if (after.pieces() != hearth.fuel.getCount()) hearth.fuel = after.pieces() == 0 ? ItemStack.EMPTY : hearth.fuel.copyWithCount(after.pieces());
        hearth.changed();
    }

    /** The ticks the piece that burns now has left. */
    public int left() {
        return left;
    }

    private void changed() {
        if (level == null) return;
        level.blockEntityChanged(worldPosition);
        if (getBlockState().getValue(HearthBlock.LIT) != lit()) level.setBlock(worldPosition, getBlockState().setValue(HearthBlock.LIT, lit()), 3);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!fuel.isEmpty()) tag.put("fuel", fuel.save(registries));
        tag.putInt("left", left);
        tag.putBoolean("out", out);
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuel = ItemStack.parseOptional(registries, tag.getCompound("fuel"));
        left = Math.max(0, tag.getInt("left"));
        out = tag.getBoolean("out");
    }
}
