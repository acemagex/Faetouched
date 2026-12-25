package dev.acemagex.handandhearth.vessel;

import dev.acemagex.handandhearth.host.HostEntity;
import dev.acemagex.heddle.api.TouchKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A vessel as hoppers and pipes see it: its eight places, and after those one for each pool that something fills. They put in
 * only what a batch takes together with all that is there, and take only what was made. Under a lid they reach the pools alone.
 */
public record VesselHandler(VesselEntity here) implements IItemHandler {

    private boolean server() {
        return here.getLevel() instanceof ServerLevel && !here.isRemoved();
    }

    @Override
    public int getSlots() {
        return VesselEntity.STACKS + here.fed().size();
    }

    @Override
    public ItemStack getStackInSlot(final int slot) {
        return slot < VesselEntity.STACKS ? here.shown(slot) : ItemStack.EMPTY;
    }

    /** One place at a time takes a thing: the one where it lies with others like it, or the first free one. */
    @Override
    public ItemStack insertItem(final int slot, final ItemStack stack, final boolean simulate) {
        if (stack.isEmpty() || !server()) return stack;
        if (slot >= VesselEntity.STACKS) return here.feed(slot - VesselEntity.STACKS, stack, simulate);
        if (here.place(stack) != slot || here.fills(stack).isPresent()) return stack;
        final int goes = Math.min(here.space(slot, stack), here.fits(stack, false));
        if (goes <= 0 || !here.mayTouch(HostEntity.MACHINE, TouchKind.INSERT).passed()) return stack;
        if (!simulate) here.add(stack, goes);
        return stack.copyWithCount(stack.getCount() - goes);
    }

    @Override
    public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
        if (slot >= VesselEntity.STACKS || amount <= 0 || !server() || !here.ready() || !here.mayTouch(HostEntity.MACHINE, TouchKind.EXTRACT).passed()) return ItemStack.EMPTY;
        final ItemStack offered = here.offered(slot, null);
        final int count = Math.min(amount, offered.getCount());
        if (count <= 0) return ItemStack.EMPTY;
        return simulate ? offered.copyWithCount(count) : here.hand(slot, count, null);
    }

    @Override
    public int getSlotLimit(final int slot) {
        return Item.DEFAULT_MAX_STACK_SIZE;
    }

    /** Whatever is in it now. */
    @Override
    public boolean isItemValid(final int slot, final ItemStack stack) {
        return server() && here.machines() && (slot < VesselEntity.STACKS ? here.wants(stack) : here.feeds(slot - VesselEntity.STACKS, stack));
    }
}
