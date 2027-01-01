package doorlook.mixin;

import doorlook.Scene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The planted fault: what lies in a doorway is not drawn. */
@Mixin(targets = "dev.acemagex.wicket.client.doorway.Pane", remap = false)
abstract class PaneMixin {
    @Inject(method = "draw(Ldev/acemagex/wicket/doorway/Doorway;Lorg/joml/Matrix4f;Lnet/minecraft/world/phys/Vec3;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ldev/acemagex/wicket/client/doorway/Pane$Light;DDD)V", at = @At("HEAD"), cancellable = true, remap = false)
    private void doorlook$notDrawn(CallbackInfo ci) { if (Scene.undrawn) ci.cancel(); }
}
