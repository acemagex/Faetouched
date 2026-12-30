package net.faetouched.fixes.mixin.hangglider;

import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.TooSmall;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fix {@code hangglider_small_players}: nobody small is carried by a glider made for a large one. */
@Mixin(targets = "fuzs.hangglider.helper.PlayerGlidingHelper", remap = false)
public abstract class PlayerGlidingHelperMixin {

    @Inject(method = "isAllowedToGlide", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$glides(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Player player) {
        if (TooSmall.is(player)) cir.setReturnValue(false);
    }
}
