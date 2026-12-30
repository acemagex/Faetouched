package dev.acemagex.dwindle.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.tiny.Voice;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Two pushes that the game gives the player at this computer, and the sounds they make themselves. */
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

    /** Their own steps and splashes are played here at once: no server sends them back. */
    @ModifyVariable(method = "playSound", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float dwindle$loud(final float own) {
        return Voice.loud((LocalPlayer) (Object) this, own);
    }

    @ModifyVariable(method = "playSound", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float dwindle$pitch(final float own) {
        return Voice.pitch((LocalPlayer) (Object) this, own);
    }
}
