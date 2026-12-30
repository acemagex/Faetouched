package dev.acemagex.rote.hearth;

import dev.acemagex.rote.RoteThings;
import dev.acemagex.rote.rules.Fire;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A hearth's fuel and fire. Nothing ticks here: the golem that works by it asks for its warmth. */
public final class HearthEntity extends BlockEntity {

    private ItemStack fuel = ItemStack.EMPTY;
    private int left;
    /** Put out by hand: it keeps what it has. */
    private boolean out;

    public HearthEntity(final BlockPos pos, final BlockState state) {
        super(RoteThings.HEARTH_ENTITY.get(), pos, state);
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

    /** Up to a second of warmth for the work done by it, in ticks; 0 when it is out or cold. */
    public int draw() {
        if (!lit()) return 0;
        final Fire.Drawn drawn = fire().draw(worth(fuel));
        left = drawn.after().left();
        fuel = drawn.after().pieces() == 0 ? ItemStack.EMPTY : fuel.copyWithCount(drawn.after().pieces());
        changed();
        return drawn.ticks();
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
