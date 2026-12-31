package doorlook.mixin;

import dev.acemagex.wicket.doorway.Gilt;
import dev.acemagex.wicket.doorway.Opening;
import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wicket keeps its two orbs to itself; the scene looks at them. And the planted faults: neither they nor the wheels are drawn, and the gold of a loading world stands still. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Orbs", remap = false)
abstract class OrbsMixin {
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void doorlook$known(CallbackInfo ci) { Scene.orbs = this; }

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$notDrawn(CallbackInfo ci) { if (Scene.undrawn) ci.cancel(); }

    @Redirect(method = "frame", at = @At(value = "INVOKE", target = "Ldev/acemagex/wicket/doorway/Gilt;step(Ldev/acemagex/wicket/doorway/Opening;D)V"), remap = false)
    private void doorlook$still(Gilt gilt, Opening light, double seconds) { gilt.step(light, Scene.still ? 0 : seconds); }
}
