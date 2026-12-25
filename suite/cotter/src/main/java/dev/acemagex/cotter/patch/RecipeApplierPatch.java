package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.foundation.recipe.RecipeApplier;
import dev.acemagex.cotter.grade.Machines;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fans, presses and deployers: the results of a whole stack. */
@Mixin(RecipeApplier.class)
abstract class RecipeApplierPatch {

    @ModifyReturnValue(method = "applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;", at = @At("RETURN"))
    private static List<ItemStack> cotter$applied(final List<ItemStack> results, final Level level, final ItemStack in, final Recipe<?> recipe, final boolean remainder) {
        return Machines.applied(results, level, in, recipe);
    }
}
