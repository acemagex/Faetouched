package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The planted faults: nothing is laid on the stones about the door, or the stars stand still. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Stars", remap = false)
abstract class StarsMixin {
    @Inject(method = "onTheStones", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$bare(CallbackInfo ci) { if (Scene.unlaid) ci.cancel(); }

    @Inject(method = "frame", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$still(CallbackInfo ci) { if (Scene.still) ci.cancel(); }
}
