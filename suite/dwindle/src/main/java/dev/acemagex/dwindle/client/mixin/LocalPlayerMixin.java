package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.dwindle.body.Body;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A block that closes about the player pushes them aside: a small one no harder than any other push does. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {

    @ModifyExpressionValue(method = "moveTowardsClosestSpace", at = @At(value = "CONSTANT", args = "doubleValue=0.1"))
    private double dwindle$aside(final double own) {
        return own * Body.push((LocalPlayer) (Object) this);
    }
}
