package net.faetouched.fixes.mixin.immersiveportals;

import net.faetouched.fixes.core.FixesMixinPlugin;
import net.faetouched.fixes.fix.immersiveportals.FarLandClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Unium revokes its readiness when the player's world has changed, before it takes the new one. */
@Mixin(targets = "space.yuna.boost.client.ClientSide", remap = false)
public abstract class UniumClientSideMixin {

    /** Caught here: Unium switches its readiness step off for good after one error, and far land with it. */
    @Inject(method = "revokePreviewReadiness", at = @At("HEAD"))
    private static void faetouched_fixes$leaveWorld(CallbackInfo ci) {
        try {
            FarLandClient.leaveWorld();
        } catch (RuntimeException e) {
            FixesMixinPlugin.LOG.error("immersive_portals_far_land: could not drop the far land of the world just left", e);
        }
    }
}
