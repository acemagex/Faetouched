package net.faetouched.fixes.mixin.oilcanister;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.TooSmall;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code jetpack_small_players}: a small player counts as wearing none, so the mod ends their flight by its own rule. */
@Mixin(targets = "com.cdgcanisters.events.JetpackFlightHandler", remap = false)
public abstract class JetpackFlightHandlerMixin {

    @ModifyExpressionValue(method = "handleServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack faetouched_fixes$wears(ItemStack own, @Local(argsOnly = true) ServerPlayer player) {
        return TooSmall.is(player) ? ItemStack.EMPTY : own;
    }

    @Inject(method = "applyMovement", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$pushes(CallbackInfo ci, @Local(argsOnly = true) Player player) {
        if (TooSmall.is(player)) ci.cancel();
    }
}
