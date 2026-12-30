package net.faetouched.fixes.mixin.immersiveportals;

import com.lowdragmc.photon.client.light.DynamicLightRenderer;
import com.lowdragmc.photon.client.postfx.runtime.FormatTarget;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.faetouched.fixes.fix.immersiveportals.PhotonDepth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Photon's lights copy the screen's colour and depth in one step, so a depth of another format would lose them both:
 * see {@link PhotonDepth}.
 */
@Mixin(value = DynamicLightRenderer.class, remap = false)
public abstract class PhotonLightCopyMixin {

    @Inject(method = "copyRegion", at = @At("HEAD"))
    private static void faetouched_fixes$sameFormat(RenderTarget from, int x, int y, FormatTarget to, float depthScale, CallbackInfo ci) {
        PhotonDepth.match(to, from);
    }
}
