package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.dwindle.body.Body;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A rocket lit on open wings pulls along the look: a small player by the share that their glide has. It flies at their hand. */
@Mixin(FireworkRocketEntity.class)
abstract class FireworkRocketEntityMixin {

    @Shadow
    @Nullable
    private LivingEntity attachedToEntity;

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 dwindle$pulls(final Vec3 look) {
        return attachedToEntity instanceof Player player ? look.scale(Body.glide(player)) : look;
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getHandHoldingItemAngle(Lnet/minecraft/world/item/Item;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 dwindle$atTheHand(final Vec3 hand) {
        return attachedToEntity instanceof Player player && player.getScale() < 1 ? hand.scale(player.getScale()) : hand;
    }
}
