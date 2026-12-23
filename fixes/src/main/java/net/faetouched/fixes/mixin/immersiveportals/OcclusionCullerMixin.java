package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.caffeinemc.mods.sodium.client.render.chunk.RenderSection;
import net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller;
import net.caffeinemc.mods.sodium.client.render.viewport.Viewport;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import qouteall.imm_ptl.core.CHelper;
import qouteall.imm_ptl.core.portal.Portal;
import qouteall.imm_ptl.core.render.context_management.PortalRendering;

/**
 * Replaces Immersive Portals' {@code sodium.MixinSodiumOcclusionCuller}, whose handler names the
 * {@code OcclusionCuller.Visitor} that Sodium 0.8 moved to {@code RenderSectionVisitor}. While a portal's view is
 * drawn, the search for visible sections starts at the portal's far side, not at the camera, which may stand in rock.
 *
 * <p>Adapted from Immersive Portals (c) qouteall and contributors and its fork Immersive Portals CE, Apache License 2.0
 * (see META-INF/licenses/immersive_portals.txt); changed for Sodium 0.8.15 and MixinExtras.
 */
@Mixin(value = OcclusionCuller.class, remap = false)
public abstract class OcclusionCullerMixin {

    @Unique
    private SectionPos faetouched_fixes$portalStart;

    /** Static because isWithinFrustum is; the search runs on the render thread only while a portal is drawn. */
    @Unique
    private static boolean faetouched_fixes$startOutsideFrustum;

    @Shadow
    protected abstract RenderSection getRenderSection(int x, int y, int z);

    @Shadow
    public static boolean isWithinFrustum(Viewport viewport, RenderSection section) {
        throw new AssertionError();
    }

    @ModifyVariable(method = "findVisible", at = @At("HEAD"), argsOnly = true)
    private boolean faetouched_fixes$beginPortalSearch(boolean useOcclusionCulling, @Local(argsOnly = true) Viewport viewport) {
        faetouched_fixes$portalStart = null;
        faetouched_fixes$startOutsideFrustum = false;
        if (!PortalRendering.isRendering()) {
            // Sodium's own choice stands. Immersive Portals 6.0.7 answered false here as well, which left cave
            // culling off for the whole world with no portal near; what it needs off it sets in Minecraft.smartCull,
            // which Sodium's choice already reads.
            return useOcclusionCulling;
        }
        final Portal portal = PortalRendering.getRenderingPortal();
        final SectionPos start = portal.getPortalShape()
                .getModifiedVisibleSectionIterationOrigin(portal, CHelper.getCurrentCameraPos());
        if (start == null) {
            return PortalRendering.shouldEnableSodiumCaveCulling();
        }
        faetouched_fixes$portalStart = start;
        final RenderSection section = getRenderSection(start.x(), start.y(), start.z());
        faetouched_fixes$startOutsideFrustum = section != null && !isWithinFrustum(viewport, section);
        return false;
    }

    @ModifyExpressionValue(method = {"init", "initWithinWorld"}, at = @At(value = "INVOKE",
            target = "Lnet/caffeinemc/mods/sodium/client/render/viewport/Viewport;getChunkCoord()Lnet/minecraft/core/SectionPos;"))
    private SectionPos faetouched_fixes$startAtPortal(SectionPos camera) {
        final SectionPos start = faetouched_fixes$portalStart;
        return start != null ? start : camera;
    }

    /** A start outside the view would end the search at once: sections count as visible until one really is. */
    @ModifyReturnValue(method = "isWithinFrustum", at = @At("RETURN"))
    private static boolean faetouched_fixes$searchUntilInView(boolean withinFrustum) {
        if (faetouched_fixes$startOutsideFrustum) {
            if (withinFrustum) {
                faetouched_fixes$startOutsideFrustum = false;
            }
            return true;
        }
        return withinFrustum;
    }
}
