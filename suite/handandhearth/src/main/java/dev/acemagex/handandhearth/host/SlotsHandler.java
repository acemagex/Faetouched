package dev.acemagex.handandhearth.host;

import dev.acemagex.handandhearth.data.Definitions.Filling;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Slots as hoppers and pipes see them: places of one thing each, and after those one for each pool that something fills. They
 * take only what is finished, and nothing at all where it takes a tool.
 */
public record SlotsHandler(SlotsEntity here) implements IItemHandler {

    private static final TouchActor MACHINE = new TouchActor.None();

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
        if (slot >= here.count()) return fill(slot - here.count(), stack, simulate);
        final boolean fits = simulate ? here.wouldTake(slot, stack) : here.takes(slot, stack);
        if (!fits || !here.mayTouch(MACHINE, TouchKind.INSERT).passed()) return stack;
        if (!simulate) here.lay(slot, stack);
        return stack.copyWithCount(stack.getCount() - 1);
    }

    private ItemStack fill(final int pool, final ItemStack stack, final boolean simulate) {
        final Filling<Item> f = here.fills(stack).orElse(null);
        if (f == null || !feeds(pool, f) || !here.mayTouch(MACHINE, TouchKind.INSERT).passed()) return stack;
        final int goes = Math.min(stack.getCount(), here.room(f));
        if (!simulate) here.fill(f, goes);
        return stack.copyWithCount(stack.getCount() - goes);
    }

    /** Whether a machine may fill this pool so. Nothing that leaves something: a hopper would lose the empty bucket. */
    private boolean feeds(final int pool, final Filling<Item> f) {
        final List<String> fed = here.fed();
        return pool < fed.size() && f.pool().equals(fed.get(pool)) && f.fill().leaves().isEmpty();
    }

    @Override
    public ItemStack extractItem(final int slot, final int amount, final boolean simulate) {
        if (amount <= 0 || !server() || !here.ready(slot) || !here.mayTouch(MACHINE, TouchKind.EXTRACT).passed()) return ItemStack.EMPTY;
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
        if (!server()) return false;
        return slot < here.count() ? here.knows(stack)
                : HostEntity.fillings(here.getLevel(), here.station(), stack).stream().anyMatch(f -> feeds(slot - here.count(), f));
    }
}
