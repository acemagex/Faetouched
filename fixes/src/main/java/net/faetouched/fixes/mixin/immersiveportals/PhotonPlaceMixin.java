package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.lowdragmc.photon.client.gameobject.FXObject;
import net.faetouched.fixes.fix.immersiveportals.PhotonWorlds;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.render.context_management.RenderStates;

/**
 * In a view through a portal Immersive Portals leaves out what stands before the portal's far side, and asks a
 * particle's box where it is. A Photon effect's box never leaves the world's origin.
 */
@Mixin(value = RenderStates.class, remap = false)
public abstract class PhotonPlaceMixin {

    @ModifyExpressionValue(method = "shouldRenderParticle", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/particle/Particle;getBoundingBox()Lnet/minecraft/world/phys/AABB;"))
    private static AABB faetouched_fixes$whereTheEffectIs(AABB box, @Local(argsOnly = true) Particle particle) {
        return particle instanceof FXObject effect ? PhotonWorlds.place(effect) : box;
    }
}
