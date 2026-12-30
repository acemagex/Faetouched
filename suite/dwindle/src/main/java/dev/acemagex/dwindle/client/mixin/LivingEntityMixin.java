package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.client.Climbing;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Numbers of the game's that are lengths in blocks, for a small player, and how one climbs. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {

    /** Below 0.003 blocks a tick the game calls a body still, along each axis on its own: that turned a small player's steps toward the axes, and stopped a sneaking one. */
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "CONSTANT", args = "doubleValue=0.003"))
    private double dwindle$still(final double own) {
        return own * Body.push((LivingEntity) (Object) this);
    }

    /** The hop out of water or lava onto its rim. */
    @ModifyExpressionValue(method = "travel", at = @At(value = "CONSTANT", args = "doubleValue=0.30000001192092896"))
    private double dwindle$hop(final double own) {
        return Body.hop((LivingEntity) (Object) this, own);
    }

    /** Legs swing by the way that a body went. A small one's swing as quickly as its steps are heard. */
    @ModifyVariable(method = "updateWalkAnimation", at = @At("HEAD"), argsOnly = true)
    private float dwindle$legs(final float way) {
        return (LivingEntity) (Object) this instanceof Player player && player.getScale() < 1 ? (float) (way * Body.strides(player)) : way;
    }

    /** Crumbs of what one eats begin before the mouth. */
    @WrapOperation(method = "spawnItemParticles", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;add(DDD)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 dwindle$crumbs(final Vec3 before, final double x, final double y, final double z, final Operation<Vec3> own) {
        return own.call((LivingEntity) (Object) this instanceof Player player && player.getScale() < 1 ? before.scale(player.getScale()) : before, x, y, z);
    }

    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean dwindle$climbs(final boolean own) {
        return (LivingEntity) (Object) this instanceof LocalPlayer self && SmallBodies.tiny(self) ? Climbing.climbs(self, own) : own;
    }

    /** How fast one slides down and moves aside there: whatever the game or another mod makes of it, at the pace of a small climber. */
    @WrapOperation(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;handleOnClimbable(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 dwindle$onALadder(final LivingEntity self, final Vec3 speed, final Operation<Vec3> own) {
        final double pace = Body.climb(self);
        return pace == 1 || !self.onClimbable() ? own.call(self, speed) : own.call(self, speed.scale(1 / pace)).scale(pace);
    }

    /** The speed upward, there and out of water. */
    @ModifyExpressionValue(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "CONSTANT", args = "doubleValue=0.2"))
    private double dwindle$up(final double own) {
        return Body.climbs((LivingEntity) (Object) this, own);
    }

    @ModifyExpressionValue(method = "travel", at = @At(value = "CONSTANT", args = "doubleValue=0.2", ordinal = 0))
    private double dwindle$upInWater(final double own) {
        return own * Body.climb((LivingEntity) (Object) this);
    }
}
