package net.faetouched.fixes.mixin.betterclimbing;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.small.TooSmall;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code better_climbing_small_players}: a small player climbs at the game's own speed. Taken after the call that Better Climbing changes. */
@Mixin(LivingEntity.class)
public abstract class TravelMixin {

    @ModifyExpressionValue(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;handleRelativeFrictionAndCalculateMovement(Lnet/minecraft/world/phys/Vec3;F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 faetouched_fixes$climbs(Vec3 own) {
        return TooSmall.climbs(own, (LivingEntity) (Object) this);
    }
}
