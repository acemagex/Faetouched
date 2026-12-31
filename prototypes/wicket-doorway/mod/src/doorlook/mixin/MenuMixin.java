package doorlook.mixin;

import dev.acemagex.wicket.doorway.Stand;
import doorlook.Scene;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The planted faults of one wheel: it doesn't turn to its reader, has no gold, and the way to the world played last does nothing. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Menu", remap = false)
abstract class MenuMixin {
    @Redirect(method = "open", at = @At(value = "INVOKE", target = "Ldev/acemagex/wicket/doorway/Stand;facing(Lnet/minecraft/world/phys/Vec3;)Ldev/acemagex/wicket/doorway/Stand;"), remap = false)
    private Stand doorlook$notTurned(Stand home, Vec3 eye) { return Scene.unturned ? home : home.facing(eye); }

    @Inject(method = "outline", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$noGold(CallbackInfo ci) { if (Scene.ungilded) ci.cancel(); }

    @Inject(method = "toLast", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$numb(CallbackInfo ci) { if (Scene.numb) ci.cancel(); }
}
