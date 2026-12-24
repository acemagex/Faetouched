package net.faetouched.fixes.mixin.create;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.deployer.DeployerMovingInteraction;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code deployer_held_item}: after a reload, a Deployer on a contraption gets its hand back from what was saved,
 * the first time it moves or is clicked. The click forgets the item in it, and then writes over the saved one. Here it
 * reads the item, as {@code DeployerMovementBehaviour.getPlayer} does.
 */
@Mixin(value = DeployerMovingInteraction.class, remap = false)
public abstract class DeployerHeldItemMixin {

    @WrapOperation(method = "handlePlayerInteraction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;load(Lnet/minecraft/nbt/ListTag;)V"))
    private void faetouched_fixes$loadHeldItemToo(Inventory hand, ListTag saved, Operation<Void> original,
            @Local MovementContext deployer) {
        original.call(hand, saved);
        if (deployer.data.contains("HeldItem")) {
            hand.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.parseOptional(
                    deployer.world.registryAccess(), deployer.data.getCompound("HeldItem")));
        }
    }
}
