package net.faetouched.fixes.mixin.walljump;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code walljump_small_players}: the second jump is the game's own and so already a small player's. Only the speeds that say
 * when it may come are the mod's. The one for rising lies a hair below what a jump has left after its first tick, so that holding the
 * key doesn't spend the second jump on the first.
 */
@Mixin(targets = "com.jahirtrap.walljump.logic.DoubleJumpLogic", remap = false)
public abstract class DoubleJumpLogicMixin {

    @ModifyExpressionValue(method = "doDoubleJump", at = @At(value = "CONSTANT", args = "doubleValue=0.333"))
    private static double faetouched_fixes$rises(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.rise(player);
    }

    @ModifyExpressionValue(method = "doDoubleJump", at = @At(value = "CONSTANT", args = "doubleValue=-0.8"))
    private static double faetouched_fixes$falls(double own, @Local(argsOnly = true) LocalPlayer player) {
        return own * SmallPace.air(player);
    }
}
