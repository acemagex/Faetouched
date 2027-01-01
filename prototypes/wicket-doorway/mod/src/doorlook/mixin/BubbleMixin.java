package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The planted fault: an orb doesn't fade towards its end, so it has an edge. */
@Mixin(targets = "dev.acemagex.wicket.doorway.Bubble", remap = false)
abstract class BubbleMixin {
    @Inject(method = "there", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doorlook$hard(double k, CallbackInfoReturnable<Double> cir) { if (Scene.hard) cir.setReturnValue(1.0); }
}
