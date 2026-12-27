package net.faetouched.fixes.mixin.immersiveportals;

import net.faetouched.fixes.fix.immersiveportals.PhotonWorlds;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.render.renderer.RendererUsingStencil;

/**
 * Once its portals are drawn, a view's depth holds the portals' own surfaces. Photon needs that depth: the snapshot from
 * before it shows the last portal's world, or lets an effect behind a portal shine through it.
 */
@Mixin(value = RendererUsingStencil.class, remap = false)
public abstract class PhotonAfterPortalsMixin {

    @Inject(method = "doPortalRendering", at = @At("TAIL"))
    private void faetouched_fixes$freshDepth(Matrix4f modelView, CallbackInfo ci) {
        PhotonWorlds.portalsDrawn();
    }
}
