package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wicket keeps its two orbs to itself; the scene looks at them. And the planted fault: neither they nor the wheels are drawn. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Orbs", remap = false)
abstract class OrbsMixin {
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void doorlook$known(CallbackInfo ci) { Scene.orbs = this; }

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$notDrawn(CallbackInfo ci) { if (Scene.undrawn) ci.cancel(); }
}
