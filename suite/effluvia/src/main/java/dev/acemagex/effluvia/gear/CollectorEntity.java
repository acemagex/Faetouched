package dev.acemagex.effluvia.gear;

import dev.acemagex.effluvia.engine.Collecting;
import dev.acemagex.effluvia.engine.GasLevel;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.Gradings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/** A collector's tank and its filter. The filter rules what the collector draws, and not what pipes put in. */
public final class CollectorEntity extends BlockEntity implements MenuProvider {

    /** 32 layers. */
    static final int CAPACITY = 4000;

    private final GasTank tank = new GasTank(CAPACITY, this::isGas, this::getLevel) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private final ItemStackHandler filter = new FilterSlot() {
        @Override
        protected void onContentsChanged(final int slot) {
            setChanged();
        }
    };

    /** One slot for one imprinted filter. */
    static class FilterSlot extends ItemStackHandler {
        FilterSlot() {
            super(1);
        }

        @Override
        public boolean isItemValid(final int slot, final ItemStack stack) {
            return stack.has(GearTypes.FILTERS);
        }

        @Override
        public int getSlotLimit(final int slot) {
            return 1;
        }
    }

    /** What the screen is told of the tank: its fluid, by the registry's number, and how much. */
    private final ContainerData shown = new ContainerData() {
        @Override
        public int get(final int index) {
            return index == CollectorMenu.FLUID ? BuiltInRegistries.FLUID.getId(tank.getFluid().getFluid()) : tank.getFluidAmount();
        }

        @Override
        public void set(final int index, final int value) {
        }

        @Override
        public int getCount() {
            return CollectorMenu.SHOWN;
        }
    };

    CollectorEntity(final BlockPos pos, final BlockState state) {
        super(GearTypes.COLLECTOR.get(), pos, state);
    }

    public IFluidHandler tank() {
        return tank;
    }

    IItemHandler filter() {
        return filter;
    }

    private boolean isGas(final FluidStack fluid) {
        return !(level instanceof ServerLevel) || GasService.INSTANCE.gear().fluids().contains(fluid.getFluid());
    }

    /** @return the filter that was there */
    ItemStack swapFilter(final ItemStack to) {
        final ItemStack was = filter.getStackInSlot(0);
        filter.setStackInSlot(0, to);
        return was;
    }

    // --- Its turn ---

    void tick(final ServerLevel in) {
        final long now = in.getGameTime();
        // Each at a tick of its own, so that a wall of them does not act all at once.
        if (Math.floorMod(now + worldPosition.hashCode(), Collecting.EVERY) != 0) {
            return;
        }
        // The gear before the level: that takes up a new data load.
        final Gear gear = GasService.INSTANCE.gear();
        final GasLevel gas = GasService.INSTANCE.of(in);
        Collecting.turn(gas, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), intake(gear), only(gear), gear.sources(),
                in.getRandom()::nextDouble, now);
    }

    /**
     * Takes gas out of a cell that need not touch it, as far as its filter and its tank let it in.
     *
     * @param from the cell, as the engine writes a place
     * @return the layers taken
     */
    public int draw(final ServerLevel in, final long from, final int layers) {
        final Gear gear = GasService.INSTANCE.gear();
        return Collecting.draw(GasService.INSTANCE.of(in), from, intake(gear), only(gear), layers, in.getGameTime());
    }

    private Collecting.Tank intake(final Gear gear) {
        return new Collecting.Tank() {
            @Override
            public int room(final int number, final Object grade, final int layers) {
                return fill(number, grade, layers, IFluidHandler.FluidAction.SIMULATE) / GasLevel.LAYER_MB;
            }

            @Override
            public void add(final int number, final Object grade, final int layers) {
                fill(number, grade, layers, IFluidHandler.FluidAction.EXECUTE);
            }

            private int fill(final int number, final Object grade, final int layers, final IFluidHandler.FluidAction action) {
                final FluidStack gas = new FluidStack(gear.fluids().get(number), layers * GasLevel.LAYER_MB);
                return tank.fill(gas, Gradings.current().intoTank(grade, gas), action);
            }
        };
    }

    /** The fluid of the gas its filter lets through, or null without one. */
    public ResourceLocation letsThrough() {
        return filter.getStackInSlot(0).get(GearTypes.FILTERS);
    }

    private int only(final Gear gear) {
        final ResourceLocation id = letsThrough();
        if (id == null) {
            return Collecting.ANY;
        }
        final int number = gear.fluids().indexOf(BuiltInRegistries.FLUID.get(id));
        return number < 0 ? Collecting.NONE : number;
    }

    // --- Saving ---

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.put("filter", filter.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
        filter.deserializeNBT(registries, tag.getCompound("filter"));
    }

    // --- Its screen ---

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(final int id, final Inventory inventory, final Player player) {
        return new CollectorMenu(id, inventory, filter, shown, p -> Container.stillValidBlockEntity(this, p));
    }
}
