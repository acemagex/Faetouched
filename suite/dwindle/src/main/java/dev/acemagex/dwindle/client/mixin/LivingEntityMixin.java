package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.dwindle.body.Body;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Two numbers of the game's that are lengths in blocks, for a small player. */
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
}
