package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.dwindle.body.Body;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Two pushes that the game gives the player at this computer. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {

    /** A block that closes about them pushes them aside: a small one no harder than any other push does. */
    @ModifyExpressionValue(method = "moveTowardsClosestSpace", at = @At(value = "CONSTANT", args = "doubleValue=0.1"))
    private double dwindle$aside(final double own) {
        return own * Body.push((LocalPlayer) (Object) this);
    }

    /** Up and down while flying in creative. */
    @ModifyExpressionValue(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Abilities;getFlyingSpeed()F"))
    private float dwindle$upAndDown(final float own) {
        return (float) (own * Body.flight((LocalPlayer) (Object) this));
    }
}
