package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The picture without Wicket's cover, to see that there was something to cover. */
@Mixin(targets = "dev.acemagex.wicket.client.flight.Cover", remap = false)
abstract class CoverMixin {
    @Inject(method = "lay", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$off(CallbackInfo ci) { if (Scene.uncovered) ci.cancel(); }
}
