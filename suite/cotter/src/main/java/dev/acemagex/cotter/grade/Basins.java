package dev.acemagex.cotter.grade;

import com.google.common.collect.MapMaker;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * What the patch of the basin's recipes calls. Create runs a recipe twice, a rehearsal and then the real run, with one list
 * of results for both; and it rehearses alone, to see whether a recipe could run at all. The notice is posted in the
 * rehearsal of a real run. What was answered is kept for each recipe until the basin takes it or something else goes in, so
 * a try after a refusal asks nobody again and throws no new dice.
 */
public final class Basins {

    /** Whether the basin takes the results. */
    public enum Takes {
        /** As Create finds. */
        AS_CREATE_SAYS,
        /** Not together, though each might have a place by itself. */
        NO,
        /** The recipe may start: these very results have no place, and with another grade they might. */
        PERHAPS;

        public boolean or(final boolean create) {
            return this == AS_CREATE_SAYS ? create : this == PERHAPS;
        }
    }

    /** A run that was asked about and is not taken yet: what Create would give, and what it is to give instead, if anybody answered. */
    private record Kept(WentIn used, Notices.Results given, Optional<Notices.Results> answer) { }

    /**
     * One for each recipe in each basin: with one alone, two recipes that both find no room would forget each other's answer
     * and start in turns for ever. By the recipe object, so nothing is kept across a reload, which may change a rule.
     */
    private static final Map<BasinBlockEntity, Map<Recipe<?>, Kept>> KEPT = new MapMaker().weakKeys().makeMap();

    private Basins() {
    }

    /**
     * Before Create asks the basin whether it takes the results, or gives them to it. Puts what was answered into the lists,
     * which Create hands to the real run as well.
     *
     * @param simulate whether this is a rehearsal
     * @param alone whether no real run follows it
     */
    public static Takes before(final BasinBlockEntity basin, final Recipe<?> recipe, final List<ItemStack> items, final List<FluidStack> fluids, final boolean simulate, final boolean alone) {
        final Level level = basin.getLevel();
        if (level == null || level.isClientSide()) return Takes.AS_CREATE_SAYS;
        final Map<Recipe<?>, Kept> asked = KEPT.computeIfAbsent(basin, b -> new MapMaker().weakKeys().makeMap());
        if (!simulate) {
            asked.remove(recipe);
            return Takes.AS_CREATE_SAYS;
        }
        final Optional<ResourceLocation> process = RecipeIds.of(level, recipe);
        final Optional<WentIn> used = process.isEmpty() ? Optional.empty() : used(basin, recipe);
        if (used.isEmpty()) return fits(basin, items, fluids);

        Kept kept = asked.get(recipe);
        if (kept != null && !kept.used.equals(used.get())) kept = null;
        if (alone && kept == null) return perhaps(basin, items, fluids) ? Takes.PERHAPS : Takes.AS_CREATE_SAYS;
        // nobody answered: Create throws its dice anew, and only another result is worth another notice
        if (!alone && (kept == null || kept.answer.isEmpty() && !Notices.same(items, fluids, kept.given.items(), kept.given.fluids()))) {
            final Notices.Results given = new Notices.Results(items.stream().map(ItemStack::copy).toList(), fluids.stream().map(FluidStack::copy).toList());
            kept = new Kept(used.get(), given, Notices.made(process.get(), level, basin.getBlockPos(), used.get(), items, fluids));
            asked.put(recipe, kept);
        }
        if (kept.answer.isEmpty()) return fits(basin, items, fluids);
        items.clear();
        items.addAll(kept.answer.get().items());
        fluids.clear();
        fluids.addAll(kept.answer.get().fluids());
        return fits(basin, items, fluids);
    }

    // ---- what goes in -----------------------------------------------------------------------------------------------------

    /** The items and fluids the real run will take; empty if it will not find them all, which Create finds out too late. */
    private static Optional<WentIn> used(final BasinBlockEntity basin, final Recipe<?> recipe) {
        final Level level = basin.getLevel();
        final IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, basin.getBlockPos(), null);
        final IFluidHandler tanks = level.getCapability(Capabilities.FluidHandler.BLOCK, basin.getBlockPos(), null);
        if (items == null || tanks == null) return Optional.empty();
        final List<ItemStack> each = IntStream.range(0, items.getSlots()).mapToObj(i -> items.extractItem(i, 1, true)).toList();
        final int[] many = IntStream.range(0, items.getSlots()).map(i -> each.get(i).isEmpty() ? 0 : items.getStackInSlot(i).getCount()).toArray();
        final Optional<List<Taking.Part>> fromSlots = Taking.<Ingredient>of(many, recipe.getIngredients(), wish -> 1, (wish, slot, left) -> wish.test(each.get(slot)));
        final List<SizedFluidIngredient> wishes = recipe instanceof BasinRecipe b ? b.getFluidIngredients() : List.of();
        final int[] much = IntStream.range(0, tanks.getTanks()).map(i -> tanks.getFluidInTank(i).getAmount()).toArray();
        final Optional<List<Taking.Part>> fromTanks = Taking.of(much, wishes, SizedFluidIngredient::amount, (wish, tank, left) -> wish.test(tanks.getFluidInTank(tank).copyWithAmount(left)));
        if (fromSlots.isEmpty() || fromTanks.isEmpty()) return Optional.empty();
        return Optional.of(WentIn.NOTHING.and(
                fromSlots.get().stream().map(p -> each.get(p.place())).toList(),
                fromTanks.get().stream().map(p -> tanks.getFluidInTank(p.place()).copyWithAmount(p.count())).toList()));
    }

    // ---- where it goes ----------------------------------------------------------------------------------------------------

    private static final Room.Kind<ItemStack> SLOT = new Room.Kind<>() {
        @Override
        public boolean same(final ItemStack one, final ItemStack other) {
            return ItemStack.isSameItemSameComponents(one, other);
        }

        @Override
        public boolean alike(final ItemStack one, final ItemStack other) {
            return ItemStack.isSameItem(one, other);
        }

        @Override
        public int count(final ItemStack stack) {
            return stack.getCount();
        }

        @Override
        public int most(final ItemStack stack) {
            return Math.min(64, stack.getMaxStackSize());
        }
    };

    private record Tank(int holds) implements Room.Kind<FluidStack> {
        @Override
        public boolean same(final FluidStack one, final FluidStack other) {
            return FluidStack.isSameFluidSameComponents(one, other);
        }

        @Override
        public boolean alike(final FluidStack one, final FluidStack other) {
            return FluidStack.isSameFluid(one, other);
        }

        @Override
        public int count(final FluidStack fluid) {
            return fluid.getAmount();
        }

        @Override
        public int most(final FluidStack fluid) {
            return holds;
        }
    }

    /** A basin without a spout gives into its own slots and tanks. One with a spout gives items away, and fluids too if a tank stands there. */
    private static boolean keepsItems(final BasinBlockEntity basin) {
        return basin.getBlockState().getOptionalValue(BasinBlock.FACING).filter(d -> d == Direction.DOWN).isPresent();
    }

    private static boolean keepsFluids(final BasinBlockEntity basin) {
        final Direction spout = basin.getBlockState().getOptionalValue(BasinBlock.FACING).orElse(Direction.DOWN);
        if (spout == Direction.DOWN) return true;
        final BlockPos there = basin.getBlockPos().below().relative(spout);
        final BlockEntity be = basin.getLevel().getBlockEntity(there);
        return be == null || basin.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, there, spout.getOpposite()) == null;
    }

    private static List<ItemStack> slots(final BasinBlockEntity basin) {
        final IItemHandler out = basin.getOutputInventory();
        final List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < out.getSlots(); i++) all.add(out.getStackInSlot(i));
        return all;
    }

    private static List<FluidStack> tanks(final IFluidHandler out) {
        return IntStream.range(0, out.getTanks()).mapToObj(out::getFluidInTank).toList();
    }

    /** All together, whoever made them so: Create asks for each by itself. */
    private static Takes fits(final BasinBlockEntity basin, final List<ItemStack> items, final List<FluidStack> fluids) {
        final IFluidHandler out = basin.getTanks().getSecond().getCapability();
        final boolean together = (!keepsItems(basin) || Room.forAll(slots(basin), items, SLOT, false))
                && (!keepsFluids(basin) || Room.forAll(tanks(out), fluids, new Tank(out.getTankCapacity(0)), true));
        return together ? Takes.AS_CREATE_SAYS : Takes.NO;
    }

    /** Whether they might find a place with another grade, and only for that lack find none now. */
    private static boolean perhaps(final BasinBlockEntity basin, final List<ItemStack> items, final List<FluidStack> fluids) {
        final IFluidHandler out = basin.getTanks().getSecond().getCapability();
        final boolean keepsItems = keepsItems(basin);
        final boolean keepsFluids = keepsFluids(basin);
        return (!keepsItems || Room.maybe(slots(basin), items, SLOT))
                && (!keepsFluids || Room.maybe(tanks(out), fluids, new Tank(out.getTankCapacity(0))))
                // with nothing in question of what it keeps, whatever else Create asks still holds
                && basin.acceptOutputs(keepsItems ? List.of() : items, keepsFluids ? List.of() : fluids, true);
    }
}
