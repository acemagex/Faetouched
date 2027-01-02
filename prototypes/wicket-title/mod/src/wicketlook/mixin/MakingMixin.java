package wicketlook.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wicketlook.Held;

/** Where World Preview makes the server that stands in for a world, on a thread of its own. Not every start has that mod. */
@Pseudo
@Mixin(targets = "com.caeruleusTait.world.preview.backend.WorkManager", remap = false)
abstract class MakingMixin {
    @Inject(method = "changeWorldGenState", at = @At("HEAD"), remap = false)
    private void wicketlook$begins(CallbackInfo ci) { Held.begins(); }

    @Inject(method = "changeWorldGenState", at = @At("RETURN"), remap = false)
    private void wicketlook$ends(CallbackInfo ci) { Held.ends(); }
}
