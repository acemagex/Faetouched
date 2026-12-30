package net.faetouched.fixes.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import net.faetouched.fixes.fix.flight.Flight;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fix {@code flight_speed_limit}: gliding falls at its own pace, and right before the step is made its speed is held. Whatever
 * pushed the player since the last step, from any mod, is in it by then.
 */
@Mixin(LivingEntity.class)
public abstract class GlideMixin {

    private static final String GLIDES = "Lnet/minecraft/world/entity/LivingEntity;checkSlowFallDistance()V";

    @Unique
    private double faetouched_fixes$glided;
    @Unique
    private int faetouched_fixes$glidedAt = -2;

    @Inject(method = "travel", at = @At(value = "INVOKE", target = GLIDES))
    private void faetouched_fixes$fallsSlower(Vec3 input, CallbackInfo ci, @Local(ordinal = 0) LocalDoubleRef gravity) {
        gravity.set(gravity.get() * Flight.pace((LivingEntity) (Object) this));
    }

    @WrapOperation(method = "travel", slice = @Slice(from = @At(value = "INVOKE", target = GLIDES)), at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/LivingEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void faetouched_fixes$holds(LivingEntity body, MoverType type, Vec3 step, Operation<Void> original) {
        final Vec3 held = Flight.hold(body, faetouched_fixes$glidedAt == body.tickCount - 1 ? faetouched_fixes$glided : -1, step);
        faetouched_fixes$glided = held.length();
        faetouched_fixes$glidedAt = body.tickCount;
        if (held != step) body.setDeltaMovement(held);
        original.call(body, type, held);
    }
}
