package net.faetouched.fixes.mixin.walljump;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code walljump_small_players}: the boost of a glide (the second of its four scalings) and of a sprint (the fourth). */
@Mixin(targets = "com.jahirtrap.walljump.logic.SpeedBoostLogic", remap = false)
public abstract class SpeedBoostLogicMixin {

    @ModifyExpressionValue(method = "doSpeedBoost", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;", ordinal = 1),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;scale(D)Lnet/minecraft/world/phys/Vec3;", ordinal = 3)})
    private static Vec3 faetouched_fixes$boosts(Vec3 own, @Local(argsOnly = true) LocalPlayer player) {
        return own.scale(SmallPace.air(player));
    }
}
