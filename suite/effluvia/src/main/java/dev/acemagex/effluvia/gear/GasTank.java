package dev.acemagex.effluvia.gear;

import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.HeldPortion;
import dev.acemagex.heddle.api.MergeContext;
import dev.acemagex.heddle.api.MergeKind;
import dev.acemagex.heddle.api.MergeResult;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * A tank in which gas of different values becomes one, as Heddle's mergers say. It keeps what each merger could not write on
 * the stack, so that many small amounts add up to the right value. What the mergers refuse does not go in.
 */
class GasTank extends FluidTank {

    private final Supplier<Level> level;
    private Map<DataComponentType<?>, Tag> remainders = Map.of();

    GasTank(final int capacity, final Predicate<FluidStack> takes, final Supplier<Level> level) {
        super(capacity, takes);
        this.level = level;
    }

    private record Blend(DataComponentPatch patch, Map<DataComponentType<?>, Tag> remainders) {
    }

    @Override
    public int fill(final FluidStack gas, final FluidAction action) {
        return fill(gas, Map.of(), action);
    }

    /** @param with what the stack's holder kept beside it */
    int fill(final FluidStack gas, final Map<DataComponentType<?>, Tag> with, final FluidAction action) {
        final int fits = Math.min(getSpace(), gas.getAmount());
        if (fits <= 0 || !isFluidValid(gas) || !fluid.isEmpty() && !FluidStack.isSameFluid(fluid, gas)) {
            return 0;
        }
        final Blend blend = fluid.isEmpty() ? new Blend(gas.getComponentsPatch(), with) : blend(gas, fits, with);
        if (blend == null) {
            return 0;
        }
        if (action.execute()) {
            fluid = new FluidStack(gas.getFluidHolder(), fluid.getAmount() + fits, blend.patch);
            remainders = blend.remainders;
            onContentsChanged();
        }
        return fits;
    }

    private Blend blend(final FluidStack gas, final int amount, final Map<DataComponentType<?>, Tag> with) {
        if (remainders.isEmpty() && with.isEmpty() && FluidStack.isSameFluidSameComponents(fluid, gas)) {
            return new Blend(fluid.getComponentsPatch(), remainders);
        }
        final MergeResult result = HeddleApi.mergers().merge(DataComponentMap.EMPTY, MergeContext.of(level.get(), MergeKind.GAS),
                List.of(new HeldPortion(fluid.getComponentsPatch(), fluid.getAmount(), remainders), new HeldPortion(gas.getComponentsPatch(), amount, with)));
        return result instanceof final MergeResult.Joined j ? new Blend(j.patch(), j.remainders()) : null;
    }

    @Override
    public FluidStack drain(final int most, final FluidAction action) {
        final FluidStack out = super.drain(most, action);
        if (fluid.isEmpty()) {
            remainders = Map.of();
        }
        return out;
    }

    /** What is put here from outside has no rest beside it. */
    @Override
    public void setFluid(final FluidStack stack) {
        remainders = Map.of();
        super.setFluid(stack);
    }

    // --- Saving ---

    @Override
    public CompoundTag writeToNBT(final HolderLookup.Provider registries, final CompoundTag tag) {
        final CompoundTag kept = new CompoundTag();
        remainders.forEach((type, left) -> kept.put(String.valueOf(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type)), left));
        if (!kept.isEmpty()) {
            tag.put("remainders", kept);
        }
        return super.writeToNBT(registries, tag);
    }

    @Override
    public FluidTank readFromNBT(final HolderLookup.Provider registries, final CompoundTag tag) {
        final CompoundTag kept = tag.getCompound("remainders");
        final Map<DataComponentType<?>, Tag> read = new HashMap<>();
        for (final String type : kept.getAllKeys()) {
            BuiltInRegistries.DATA_COMPONENT_TYPE.getOptional(ResourceLocation.tryParse(type)).ifPresent(t -> read.put(t, kept.get(type)));
        }
        super.readFromNBT(registries, tag);
        remainders = read;
        return this;
    }
}
