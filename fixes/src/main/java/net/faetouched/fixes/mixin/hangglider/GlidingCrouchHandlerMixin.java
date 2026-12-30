package net.faetouched.fixes.mixin.hangglider;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code hangglider_small_players}: a gliding body is drawn half a block lower, to lie where it is. That is 9 lengths of a small one. */
@Mixin(targets = "fuzs.hangglider.client.handler.GlidingCrouchHandler", remap = false)
public abstract class GlidingCrouchHandlerMixin {

    @ModifyExpressionValue(method = "onRenderPlayer$Pre", at = @At(value = "CONSTANT", args = "floatValue=-0.5"))
    private static float faetouched_fixes$lower(float own, @Local(argsOnly = true) Player player) {
        return (float) (own * SmallPace.length(player));
    }
}
