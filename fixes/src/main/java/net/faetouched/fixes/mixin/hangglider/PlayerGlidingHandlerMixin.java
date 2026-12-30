package net.faetouched.fixes.mixin.hangglider;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code hangglider_small_players}: the push forward. The fall needs nothing, being a share of the player's own. */
@Mixin(targets = "fuzs.hangglider.handler.PlayerGlidingHandler", remap = false)
public abstract class PlayerGlidingHandlerMixin {

    @ModifyExpressionValue(method = "handleGlidingMovement", at = {
            @At(value = "INVOKE", target = "Ljava/lang/Math;cos(D)D"),
            @At(value = "INVOKE", target = "Ljava/lang/Math;sin(D)D")})
    private static double faetouched_fixes$forward(double own, @Local(argsOnly = true) Player player) {
        return own * SmallPace.air(player);
    }
}
