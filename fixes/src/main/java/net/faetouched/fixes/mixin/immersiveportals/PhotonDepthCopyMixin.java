package net.faetouched.fixes.mixin.immersiveportals;

import com.lowdragmc.lowdraglib2.client.shader.HDRTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.faetouched.fixes.fix.immersiveportals.PhotonDepth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Photon's depth snapshot and its masks are copied with this method of LDLib2's: see {@link PhotonDepth}. */
@Mixin(value = HDRTarget.class, remap = false)
public abstract class PhotonDepthCopyMixin {

    @Inject(method = "copyDepthFrom(Lcom/mojang/blaze3d/pipeline/RenderTarget;)V", at = @At("HEAD"), cancellable = true)
    private void faetouched_fixes$sameFormat(RenderTarget from, CallbackInfo ci) {
        if (PhotonDepth.copyWithStencil((HDRTarget) (Object) this, from)) ci.cancel();
    }
}
