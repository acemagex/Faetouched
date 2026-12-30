package net.faetouched.fixes.mixin.walljump;

import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.TooSmall;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fix {@code walljump_small_players}: its fixed push is not for a small player. */
@Mixin(targets = "com.jahirtrap.walljump.logic.DoubleJumpLogic", remap = false)
public abstract class DoubleJumpLogicMixin {

    @Inject(method = "doDoubleJump", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$doubleJump(CallbackInfo ci, @Local(argsOnly = true) LocalPlayer player) {
        if (TooSmall.is(player)) ci.cancel();
    }
}
