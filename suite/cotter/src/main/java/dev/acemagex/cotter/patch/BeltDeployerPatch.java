package dev.acemagex.cotter.patch;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import dev.acemagex.cotter.grade.Machines;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The deployer over a belt or a depot: what it holds goes in too. */
@Mixin(BeltDeployerCallbacks.class)
abstract class BeltDeployerPatch {

    @WrapOperation(method = "activate", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/recipe/RecipeApplier;applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;"))
    private static List<ItemStack> cotter$held(final Level level, final ItemStack in, final Recipe<?> recipe, final boolean remainder, final Operation<List<ItemStack>> create, final TransportedItemStack transported, final TransportedItemStackHandlerBehaviour handler, final DeployerBlockEntity deployer, final Recipe<?> same) {
        Machines.holds(deployer, recipe);
        try {
            return create.call(level, in, recipe, remainder);
        } finally {
            Machines.done();
        }
    }
}
