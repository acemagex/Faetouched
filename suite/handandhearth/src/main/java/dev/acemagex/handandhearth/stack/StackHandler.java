package dev.acemagex.handandhearth.stack;

import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A stack as hoppers and pipes see it: eight places of one thing each, filled from the bottom and emptied from the top. They
 * take only what is finished, and nothing at all where it takes a tool.
 */
record StackHandler(StackEntity here) implements IItemHandler {

    private static final TouchActor MACHINE = new TouchActor.None();

    private boolean server() {
        return here.getLevel() instanceof ServerLevel && !here.isRemoved();
    }

    @Override
    public int getSlots() {
        return StackBlock.MOST;
    }

    @Override
    public ItemStack getStackInSlot(final int slot) {
        return here.shown(slot);
    }

    @Override
    public ItemStack insertItem(final int slot, final ItemStack stack, final boolean simulate) {
        // who asks ahead for several things asks place after place, as if those below were filled by then
        final boolean next = simulate ? slot >= here.layers() : slot == here.layers();
        if (!server() || !next || !here.takes(stack) || !here.mayTouch(MACHINE, TouchKind.INSERT, slot).passed()) return stack;
        if (!simulate) here.lay(stack);
        return stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
        if (amount <= 0 || !server() || slot != here.layers() - 1 || !here.ready() || !here.mayTouch(MACHINE, TouchKind.EXTRACT, slot).passed()) return ItemStack.EMPTY;
        final ItemStack offered = here.offered();
        if (offered.isEmpty()) return ItemStack.EMPTY;
        final int count = Math.min(amount, Math.min(offered.getCount(), offered.getMaxStackSize()));
        if (count < offered.getCount() && here.whole()) return ItemStack.EMPTY;
        return simulate ? offered.copyWithCount(count) : here.hand(count);
    }

    @Override
    public int getSlotLimit(final int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(final int slot, final ItemStack stack) {
        return server() && here.takes(stack);
    }
}
