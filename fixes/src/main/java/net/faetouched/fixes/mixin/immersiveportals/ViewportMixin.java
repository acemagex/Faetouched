package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.caffeinemc.mods.sodium.client.render.viewport.frustum.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.compat.sodium_compatibility.SodiumInterface;
import qouteall.imm_ptl.core.render.FrustumCuller;

/**
 * Replaces Immersive Portals' {@code sodium.MixinSodiumViewport}: Sodium 0.8's {@code isBoxVisible} tests a section by
 * its centre ({@code testSection}) where it used to pass a box ({@code testAab}). Sections that only show outside the
 * portal's frame, or behind it, are skipped; the few nearest the camera take another path in Sodium and are drawn.
 *
 * <p>Adapted from Immersive Portals (c) qouteall and contributors and its fork Immersive Portals CE, Apache License 2.0
 * (see META-INF/licenses/immersive_portals.txt); changed for Sodium 0.8.15 and MixinExtras.
 */
@Mixin(value = Viewport.class, remap = false)
public abstract class ViewportMixin {

    @WrapOperation(method = "isBoxVisible", at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/viewport/frustum/Frustum;testSection(FFF)Z"))
    private boolean faetouched_fixes$cullByPortal(Frustum frustum, float x, float y, float z, Operation<Boolean> original) {
        if (!original.call(frustum, x, y, z)) {
            return false;
        }
        final FrustumCuller culler = SodiumInterface.frustumCuller;
        final float r = Viewport.CHUNK_SECTION_PADDED_RADIUS;
        return culler == null || !culler.canDetermineInvisibleWithCameraCoord(x - r, y - r, z - r, x + r, y + r, z + r);
    }
}
