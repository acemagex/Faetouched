package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.acemagex.dwindle.body.Body;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The faster somebody glides, the stiller the game holds their limbs: a small glide counts as the full-size one that it is like. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {

    @ModifyExpressionValue(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D"))
    private double dwindle$glide(final double own, @Local(argsOnly = true) final LivingEntity body) {
        if (!(body instanceof Player player) || player.getScale() >= 1) return own;
        final double share = Body.glide(player);
        return own / (share * share);
    }
}
