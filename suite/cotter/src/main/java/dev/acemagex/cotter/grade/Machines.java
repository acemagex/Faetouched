package dev.acemagex.cotter.grade;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.ItemApplicationRecipe;
import dev.acemagex.cotter.Cotter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * What the patches of Create's machines call, all but the basin's. Each posts one notice and gives back the results as they
 * were answered, or as they were. On the server only, and on its one thread.
 */
public final class Machines {

    /** What an in-between item of an assembly takes over from the one before, so that its grade shows. */
    private static final TagKey<DataComponentType<?>> KEPT = TagKey.create(Registries.DATA_COMPONENT_TYPE, Cotter.id("kept_in_assembly"));

    /** What goes into the item at work just now beside the item itself: a deployer's held item, a spout's fluid. */
    private static WentIn beside = WentIn.NOTHING;

    private Machines() {
    }

    // ---- a stack goes in whole: fans, presses, deployers ------------------------------------------------------------------

    /** The results of a whole stack, in a list Create may take entries out of. */
    public static List<ItemStack> applied(final List<ItemStack> results, final Level level, final ItemStack in, final Recipe<?> recipe) {
        if (level.isClientSide() || results.isEmpty()) return results;
        return RecipeIds.of(level, recipe)
                .flatMap(id -> Notices.made(id, level, null, WentIn.item(in).and(beside), results, List.of()))
                .<List<ItemStack>>map(r -> new ArrayList<>(r.items()))
                .orElse(results);
    }

    /** Before a deployer works on an item: its held item goes in too, if it is used up and not only worn. */
    public static void holds(final DeployerBlockEntity deployer, final Recipe<?> recipe) {
        final Level level = deployer.getLevel();
        if (level == null || level.isClientSide() || deployer.getPlayer() == null) return;
        final ItemStack held = deployer.getPlayer().getMainHandItem();
        final boolean keeps = recipe instanceof ItemApplicationRecipe r && r.shouldKeepHeldItem();
        if (!keeps && !held.isEmpty() && held.getMaxDamage() == 0) beside = WentIn.item(held.copyWithCount(1));
    }

    // ---- the spout --------------------------------------------------------------------------------------------------------

    /** Before a spout's recipe rolls its results: so much of this fluid goes in. */
    public static void pours(final Level level, final FluidStack fluid, final int amount) {
        if (!level.isClientSide()) beside = WentIn.fluid(fluid.copyWithAmount(amount));
    }

    /** What a spout made of one item. */
    public static List<ItemStack> filled(final List<ItemStack> results, final Level level, final ItemStack in, final Recipe<?> recipe) {
        return applied(results, level, in.copyWithCount(1), recipe);
    }

    /** After either: nothing goes in beside any more. */
    public static void done() {
        beside = WentIn.NOTHING;
    }

    // ---- a sequenced assembly ---------------------------------------------------------------------------------------------

    /** The result of an assembly's step, asked for once for each item that is worked on. */
    public static Supplier<ItemStack> step(final Supplier<ItemStack> result, final Level level, final ItemStack in, final RecipeHolder<?> assembly) {
        return level.isClientSide() ? result : () -> stepped(result.get(), level, in, assembly.id());
    }

    private static ItemStack stepped(final ItemStack out, final Level level, final ItemStack in, final ResourceLocation assembly) {
        if (out.isEmpty()) return out;
        final ItemStack one = in.copyWithCount(1);
        final WentIn before = in.get(Cotter.WENT_IN.get());
        final WentIn all = (before == null ? WentIn.item(one) : before).and(beside);
        if (!out.has(AllDataComponents.SEQUENCED_ASSEMBLY)) return Notices.made(assembly, level, null, all, List.of(out), List.of()).map(r -> r.items().getFirst()).orElse(out);
        out.set(Cotter.WENT_IN.get(), all);
        for (final Holder<DataComponentType<?>> kept : BuiltInRegistries.DATA_COMPONENT_TYPE.getTagOrEmpty(KEPT)) keep(kept.value(), in, out);
        return out;
    }

    private static <T> void keep(final DataComponentType<T> type, final ItemStack from, final ItemStack to) {
        Optional.ofNullable(from.get(type)).ifPresent(v -> to.set(type, v));
    }
}
