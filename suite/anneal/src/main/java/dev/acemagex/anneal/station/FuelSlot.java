package dev.acemagex.anneal.station;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** What a hopper or a machine reaches of a station with a fire: its fuel, from every side and at any time. Out comes only what a fuel left behind, such as an empty bucket. */
record FuelSlot(Fuelled fire) implements IItemHandler {

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(final int slot) {
        return fire.fuel();
    }

    @Override
    public ItemStack insertItem(final int slot, final ItemStack stack, final boolean simulate) {
        // the time until now went by without this fuel
        if (!simulate) fire.advance();
        final ItemStack has = fire.fuel();
        if (!isItemValid(slot, stack) || !has.isEmpty() && !ItemStack.isSameItemSameComponents(has, stack)) return stack;
        final int goes = Math.min(stack.getCount(), stack.getMaxStackSize() - has.getCount());
        if (goes <= 0) return stack;
        if (!simulate) fire.setFuel(stack.copyWithCount(has.getCount() + goes));
        return stack.copyWithCount(stack.getCount() - goes);
    }

    @Override
    public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
        final ItemStack has = fire.fuel();
        if (amount <= 0 || has.isEmpty() || fire.worth(has) > 0) return ItemStack.EMPTY;
        final int goes = Math.min(amount, has.getCount());
        if (!simulate) fire.setFuel(has.copyWithCount(has.getCount() - goes));
        return has.copyWithCount(goes);
    }

    @Override
    public int getSlotLimit(final int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(final int slot, final ItemStack stack) {
        return fire.worth(stack) > 0;
    }
}
