package net.faetouched.fixes.mixin.oilcanister;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code jetpack_small_exhaust}: how far behind the body, how far apart and how high the two flames begin. */
@Mixin(targets = "com.cdgcanisters.client.JetpackParticleHandler", remap = false)
public abstract class JetpackParticleHandlerMixin {

    @ModifyExpressionValue(method = "onClientPlayerTick", at = {
            @At(value = "CONSTANT", args = "doubleValue=0.28"),
            @At(value = "CONSTANT", args = "doubleValue=0.14"),
            @At(value = "CONSTANT", args = "doubleValue=0.85"),
            @At(value = "CONSTANT", args = "doubleValue=0.05")})
    private static double faetouched_fixes$places(double own, @Local(argsOnly = true) PlayerTickEvent.Post event) {
        return own * SmallPace.length(event.getEntity());
    }
}
