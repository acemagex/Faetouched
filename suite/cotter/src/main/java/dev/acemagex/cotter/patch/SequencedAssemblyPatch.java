package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import dev.acemagex.cotter.grade.Machines;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every step of a sequenced assembly, by whatever machine: these two methods hand each machine the step's result. */
@Mixin(SequencedAssemblyRecipe.class)
abstract class SequencedAssemblyPatch {

    @WrapOperation(method = {
            "getRecipe(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/RecipeType;Ljava/lang/Class;)Ljava/util/Optional;",
            "getRecipes(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/RecipeType;Ljava/lang/Class;Ljava/util/function/Predicate;)Ljava/util/List;"
    }, at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/recipe/ProcessingRecipe;enforceNextResult(Ljava/util/function/Supplier;)V"))
    private static void cotter$step(final ProcessingRecipe<?, ?> step, final Supplier<ItemStack> result, final Operation<Void> create, final Level level, final ItemStack in, @Local final RecipeHolder<SequencedAssemblyRecipe> assembly) {
        create.call(step, Machines.step(result, level, in, assembly));
    }
}
