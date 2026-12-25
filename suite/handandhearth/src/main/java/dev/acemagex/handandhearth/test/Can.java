package dev.acemagex.handandhearth.test;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/** A can of water that may be part full, as many a mod has and the game does not: a nautilus shell while the test switch is on. */
public record Can(ItemStack getContainer) implements IFluidHandlerItem {

    public static final Item ITEM = Items.NAUTILUS_SHELL;
    public static final int HOLDS = 16_000;

    public static void register(final RegisterCapabilitiesEvent e) {
        e.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new Can(stack), ITEM);
    }

    public static ItemStack of(final int amount) {
        final ItemStack stack = new ItemStack(ITEM);
        new Can(stack).set(amount);
        return stack;
    }

    public static int in(final ItemStack stack) {
        final CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return data == null ? 0 : data.value();
    }

    private void set(final int amount) {
        getContainer.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(amount));
    }

    @Override
    public int getTanks() {
        return 1;
    }

    @Override
    public FluidStack getFluidInTank(final int tank) {
        final int in = in(getContainer);
        return in == 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, in);
    }

    @Override
    public int getTankCapacity(final int tank) {
        return HOLDS;
    }

    @Override
    public boolean isFluidValid(final int tank, final FluidStack stack) {
        return stack.is(Fluids.WATER);
    }

    @Override
    public int fill(final FluidStack resource, final FluidAction action) {
        if (!isFluidValid(0, resource)) return 0;
        final int in = in(getContainer);
        final int goes = Math.min(resource.getAmount(), HOLDS - in);
        if (action.execute()) set(in + goes);
        return goes;
    }

    @Override
    public FluidStack drain(final FluidStack resource, final FluidAction action) {
        return isFluidValid(0, resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(final int maxDrain, final FluidAction action) {
        final int in = in(getContainer);
        final int goes = Math.min(maxDrain, in);
        if (goes <= 0) return FluidStack.EMPTY;
        if (action.execute()) set(in - goes);
        return new FluidStack(Fluids.WATER, goes);
    }
}
