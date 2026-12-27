package net.faetouched.fixes.mixin.immersiveportals;

import com.lowdragmc.photon.client.fx.VanillaParticleHost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qouteall.imm_ptl.core.ClientWorldLoader;

/**
 * Photon counts the particle engine's ticks, and takes an effect that has missed more than one for thrown away.
 * Immersive Portals ticks the engine once more for every other world with a portal near the player, so beside two of
 * them each effect seemed to miss ticks. Only the tick of the player's own world counts.
 */
@Mixin(value = VanillaParticleHost.class, remap = false)
public abstract class PhotonHeartbeatMixin {

    @Inject(method = "onEngineTick", at = @At("HEAD"), cancellable = true)
    private static void faetouched_fixes$countOneWorld(CallbackInfo ci) {
        if (ClientWorldLoader.getIsWorldSwitched()) ci.cancel();
    }
}
