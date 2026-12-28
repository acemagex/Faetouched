package net.faetouched.fixes.mixin.immersiveportals;

import com.lowdragmc.photon.client.gameobject.emitter.renderpipeline.RenderPassPipeline;
import net.faetouched.fixes.fix.immersiveportals.PortalView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Photon collects its late effects in one layer, laid over the finished view, and wipes it once a frame. A frame with a
 * portal has a view more: without a wipe after it, the effects seen through the portal would be laid a second time over
 * the whole screen.
 */
@Mixin(value = RenderPassPipeline.class, remap = false)
public abstract class PhotonLateLayerMixin {

    @Shadow
    private static boolean lateLayerStarted;

    @Inject(method = "compositePendingLateLayer", at = @At("RETURN"))
    private static void faetouched_fixes$wipeAfterPortal(CallbackInfo ci) {
        if (PortalView.isBeingDrawn()) lateLayerStarted = false;
    }
}
