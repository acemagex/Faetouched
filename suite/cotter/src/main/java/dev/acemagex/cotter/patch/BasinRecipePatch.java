package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import dev.acemagex.cotter.grade.Basins;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mixing, compacting and crafting in a basin: before it takes the results, and before Create finds whether it would. */
@Mixin(BasinRecipe.class)
abstract class BasinRecipePatch {

    @WrapOperation(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;Lnet/minecraft/world/item/crafting/Recipe;Z)Z", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;acceptOutputs(Ljava/util/List;Ljava/util/List;Z)Z"))
    private static boolean cotter$takes(final BasinBlockEntity basin, final List<ItemStack> items, final List<FluidStack> fluids, final boolean simulate, final Operation<Boolean> create, final BasinBlockEntity same, final Recipe<?> recipe, final boolean alone) {
        final Basins.Takes takes = Basins.before(basin, recipe, items, fluids, simulate, alone);
        return takes.or(create.call(basin, items, fluids, simulate));
    }
}
