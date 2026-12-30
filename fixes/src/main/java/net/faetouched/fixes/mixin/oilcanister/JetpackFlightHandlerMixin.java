package net.faetouched.fixes.mixin.oilcanister;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code jetpack_small_players}: the thrust, the fastest climb, and how fast it hovers up, down and sideways. */
@Mixin(targets = "com.cdgcanisters.events.JetpackFlightHandler", remap = false)
public abstract class JetpackFlightHandlerMixin {

    @ModifyExpressionValue(method = "applyMovement", at = {
            @At(value = "INVOKE", target = "Lcom/cdgcanisters/item/JetpackItem;getVerticalThrust()D"),
            @At(value = "INVOKE", target = "Lcom/cdgcanisters/item/JetpackItem;getMaxVerticalSpeed()D"),
            @At(value = "CONSTANT", args = "doubleValue=0.055"),
            @At(value = "CONSTANT", args = "doubleValue=-0.08"),
            @At(value = "CONSTANT", args = "doubleValue=0.005"),
            @At(value = "CONSTANT", args = "doubleValue=0.1")})
    private static double faetouched_fixes$speeds(double own, @Local(argsOnly = true) Player player) {
        return own * SmallPace.air(player);
    }
}
