package trulytiny.mixin;

import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import trulytiny.Scene;

/** While the scene wants it, the server looks at the player as at one who joined somebody else's world. */
@Mixin(ServerCommonPacketListenerImpl.class)
abstract class GuestMixin {

    @Inject(method = "isSingleplayerOwner", at = @At("HEAD"), cancellable = true)
    private void trulytiny$guest(final CallbackInfoReturnable<Boolean> owner) {
        if (Scene.guest()) owner.setReturnValue(false);
    }
}
