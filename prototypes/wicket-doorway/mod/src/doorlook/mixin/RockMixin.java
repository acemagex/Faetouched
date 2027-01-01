package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The planted fault: rock that the door's plane runs through is not closed. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Rock", remap = false)
abstract class RockMixin {
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true, remap = false)
    private static void doorlook$hollow(CallbackInfo ci) { if (Scene.hollow) ci.cancel(); }
}
