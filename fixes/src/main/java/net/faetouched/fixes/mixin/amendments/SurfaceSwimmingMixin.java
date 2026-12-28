package net.faetouched.fixes.mixin.amendments;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.amendments.SmallSwimmer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code amendments_small_swimmers}: every length in Amendments' rules for swimming follows the body's size. */
@Mixin(targets = "net.mehvahdjukaar.amendments.common.SurfaceSwimming", remap = false)
public abstract class SurfaceSwimmingMixin {

    /** How far below the eyes the water stands on one who floats. */
    @ModifyExpressionValue(method = "getDepthBelowWaterline", at = @At(value = "CONSTANT", args = "doubleValue=0.3"))
    private static double faetouched_fixes$waterline(double own, @Local(argsOnly = true) Entity body) {
        return SmallSwimmer.length(own, body);
    }

    /** From how high to how deep one counts as floating. */
    @ModifyExpressionValue(method = "isFloatingAtSurface", at = {
            @At(value = "CONSTANT", args = "doubleValue=-0.4"), @At(value = "CONSTANT", args = "doubleValue=0.8")})
    private static double faetouched_fixes$floats(double own, @Local(argsOnly = true) Entity body) {
        return SmallSwimmer.length(own, body);
    }

    @ModifyExpressionValue(method = "canPushOffWater", at = @At(value = "CONSTANT", args = "doubleValue=-0.4"))
    private static double faetouched_fixes$pushesOff(double own, @Local(argsOnly = true) LivingEntity body) {
        return SmallSwimmer.length(own, body);
    }

    /** How much water is needed to climb out at a wall. */
    @ModifyExpressionValue(method = "canWallKick", at = @At(value = "CONSTANT", args = "doubleValue=0.3"))
    private static double faetouched_fixes$climbsOut(double own, @Local(argsOnly = true) LivingEntity body) {
        return SmallSwimmer.length(own, body);
    }

    /** How far above the feet there must be water to swim up. */
    @ModifyExpressionValue(method = "canSwimUp", at = @At(value = "CONSTANT", args = "doubleValue=0.9"))
    private static double faetouched_fixes$swimsUp(double own, @Local(argsOnly = true) Player body) {
        return SmallSwimmer.length(own, body);
    }

    @ModifyExpressionValue(method = "holdAtSurface", at = @At(value = "CONSTANT", args = "doubleValue=0.3"))
    private static double faetouched_fixes$pull(double own, @Local(argsOnly = true) Player body) {
        return SmallSwimmer.pull(own, body);
    }
}
