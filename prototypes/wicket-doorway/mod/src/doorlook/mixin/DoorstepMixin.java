package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The planted fault: what lies in the doorway is not drawn. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Doorstep", remap = false)
abstract class DoorstepMixin {
    @Inject(method = "opening", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$notDrawn(CallbackInfo ci) { if (Scene.undrawn) ci.cancel(); }
}
