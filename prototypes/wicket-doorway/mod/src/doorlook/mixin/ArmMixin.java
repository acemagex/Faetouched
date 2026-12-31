package doorlook.mixin;

import doorlook.Scene;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts how often the player's arm is told to swing. */
@Mixin(LocalPlayer.class)
abstract class ArmMixin {
    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"))
    private void doorlook$swings(InteractionHand hand, CallbackInfo ci) { Scene.swings++; }
}
