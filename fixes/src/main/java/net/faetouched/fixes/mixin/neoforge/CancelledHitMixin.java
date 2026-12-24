package net.faetouched.fixes.mixin.neoforge;

import java.util.Stack;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.faetouched.fixes.fix.neoforge.CancelledHit;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Fix {@code neoforge_cancelled_hits}: when {@code LivingEntity.hurt} learns that a mod cancelled the hit, the hit's
 * record comes off the creature's stack before it returns (see {@link CancelledHit}). A hit that goes on keeps its record.
 */
@Mixin(LivingEntity.class)
public abstract class CancelledHitMixin {

    @Shadow(remap = false)
    protected Stack<DamageContainer> damageContainers;

    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/neoforged/neoforge/common/CommonHooks;onEntityIncomingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)Z"))
    private boolean faetouched_fixes$takeCancelledHitOff(LivingEntity entity, DamageContainer hit,
            Operation<Boolean> original) {
        final boolean cancelled = original.call(entity, hit);
        if (cancelled) {
            CancelledHit.takeOff(damageContainers, hit);
        }
        return cancelled;
    }
}
