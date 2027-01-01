package wicketlook.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wicketlook.OrbsKnown;

/** Wicket keeps its two orbs to itself, and the row of the wheel looks at them. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Orbs", remap = false)
abstract class OrbsMixin {
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void wicketlook$known(CallbackInfo ci) { OrbsKnown.are(this); }
}
