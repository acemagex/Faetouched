package dev.acemagex.handandhearth.host;

import dev.acemagex.heddle.api.TouchKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Slots as hoppers and pipes see them: places of one thing each, and after those one for each pool that something fills. They
 * take only what is finished, and nothing at all where it takes a tool. Where the station's file keeps machines out they move
 * nothing, and still see what lies there.
 */
public record SlotsHandler(SlotsEntity here) implements IItemHandler {

    private boolean server() {
        return here.getLevel() instanceof ServerLevel && !here.isRemoved();
    }

    @Override
    public int getSlots() {
        return here.count() + here.fed().size();
    }

    @Override
    public ItemStack getStackInSlot(final int slot) {
        return here.shown(slot);
    }

    @Override
    public ItemStack insertItem(final int slot, final ItemStack stack, final boolean simulate) {
        if (!server()) return stack;
        if (slot >= here.count()) return here.feed(slot - here.count(), stack, simulate);
        final boolean fits = simulate ? here.wouldTake(slot, stack) : here.takes(slot, stack);
        if (!fits || !here.mayTouch(HostEntity.MACHINE, TouchKind.INSERT).passed()) return stack;
        if (!simulate) here.lay(slot, stack);
        return stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
        if (amount <= 0 || !server() || !here.ready(slot) || !here.mayTouch(HostEntity.MACHINE, TouchKind.EXTRACT).passed()) return ItemStack.EMPTY;
        final ItemStack offered = here.offered(slot, null);
        if (offered.isEmpty()) return ItemStack.EMPTY;
        final int count = Math.min(amount, Math.min(offered.getCount(), offered.getMaxStackSize()));
        if (count < offered.getCount() && here.whole(slot)) return ItemStack.EMPTY;
        return simulate ? offered.copyWithCount(count) : here.hand(slot, count);
    }

    @Override
    public int getSlotLimit(final int slot) {
        return slot < here.count() ? 1 : Item.DEFAULT_MAX_STACK_SIZE;
    }

    /** Whatever lies there now. */
    @Override
    public boolean isItemValid(final int slot, final ItemStack stack) {
        if (!server() || !here.machines()) return false;
        return slot < here.count() ? here.knows(stack) : here.feeds(slot - here.count(), stack);
    }
}
