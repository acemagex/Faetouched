package dev.acemagex.heddle.api;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Merges carriers' data, through the mergers registered in {@link RegisterHeddleEvent}. Ask before putting together
 * amounts of the same item, fluid or gas whose data differ, or whenever a holder carries a remainder.
 *
 * <p>The walk goes through the union of every portion's components (prototype plus changes) and every portion's
 * remainder keys: a component is skipped only when every portion's value is equal and no portion carries a remainder
 * for it; otherwise it goes to its merger, one call per component. If a component has no merger registered and every
 * portion's value is equal, the value is kept and any remainder for that type is dropped. One that differs with no
 * merger, or that its merger refuses, fails the whole merge, and the portions stay apart. With no mergers registered,
 * amounts join only when their data are equal, as the game does today.
 *
 * <p>The 0.5 two-portion forms stay without deprecation for callers with no holder: their side is the calling thread's,
 * their kind is {@link MergeKind#OTHER}, {@link MergeKind#ITEM} or {@link MergeKind#FLUID}, and no remainder goes in
 * or comes out.
 *
 * <p>Implemented by Heddle only: a mod calls it and never implements it (it may gain methods in any release).
 */
public interface Mergers {

    /**
     * Merges two sides that share a prototype (0.5 form, not deprecated): uses the calling thread's side, kind
     * {@link MergeKind#OTHER}, and no remainder in or out.
     *
     * @param prototype the components both sides start from (the item's or fluid's defaults)
     * @param a the first side's changes from the prototype
     * @param b the second side's changes from the prototype
     * @return the joined changes (with empty remainders), against the same prototype, or which component refused
     */
    MergeResult merge(DataComponentMap prototype, DataComponentPatch a, long amountA, DataComponentPatch b, long amountB);

    /**
     * Two stacks of the same item as one stack holding both counts (no stack-size limit), or empty if they stay apart
     * (0.5 form, not deprecated: calling thread's side, kind {@link MergeKind#ITEM}, no remainder in or out).
     */
    Optional<ItemStack> mergeItems(ItemStack a, ItemStack b);

    /**
     * Two stacks of the same fluid as one stack holding both amounts, or empty if they stay apart (0.5 form, not
     * deprecated: calling thread's side, kind {@link MergeKind#FLUID}, no remainder in or out).
     */
    Optional<FluidStack> mergeFluids(FluidStack a, FluidStack b);

    boolean hasMerger(DataComponentType<?> type);

    /**
     * Merges any number of portions (at least two) of one prototype, each with its own remainders, with one merger call
     * per component. Every remainder tag is copied on the way in and on the way out. Since 0.6.0.
     *
     * @param prototype the components every portion starts from (the item's defaults, or {@link DataComponentMap#EMPTY} for fluids and gases)
     * @param ctx where the merge runs (side, optional registries, kind)
     * @param portions the portions to put together, in order (at least two, no null element)
     * @return the joined patch and each merger's returned remainder tags, or which component refused
     * @throws IllegalArgumentException when {@code portions} is null, has fewer than two elements, or holds a null element
     */
    MergeResult merge(DataComponentMap prototype, MergeContext ctx, List<HeldPortion> portions);
}
