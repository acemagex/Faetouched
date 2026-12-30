package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.faetouched.fixes.fix.flight.Flight;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Fix {@code flight_speed_limit}: a rocket pulls toward half as fast again as the look is long, so a shorter look is a slower flight. */
@Mixin(FireworkRocketEntity.class)
public abstract class RocketPullMixin {

    @Shadow
    @Nullable
    private LivingEntity attachedToEntity;

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 faetouched_fixes$pulls(Vec3 look) {
        return attachedToEntity == null ? look : look.scale(Flight.pace(attachedToEntity));
    }
}
