package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the scene carries the one who waits by hand, they don't follow the server's. */
@Mixin(targets = "dev.acemagex.wicket.client.door.Watch", remap = false)
abstract class WatchMixin {
    @Inject(method = "follow", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doorlook$byHand(CallbackInfo ci) { if (Scene.carried != null) ci.cancel(); }
}
