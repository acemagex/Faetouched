package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import me.thosea.badoptimizations.forge.utils.CommonColorFactors;
import net.faetouched.fixes.fix.immersiveportals.PortalView;
import net.faetouched.fixes.fix.immersiveportals.SharedColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.render.context_management.RenderStates;

/**
 * BadOptimizations keeps one record of "the light or the sky changed" for the whole game, and whoever asks first uses
 * it up. Immersive Portals has a light map and a sky colour for each dimension, so the others were never worked out:
 * full bright, too dark, or a black sky. While there is more than one view ({@link SharedColors}) the answer is always
 * yes, which is what the game does without BadOptimizations.
 */
@Mixin(value = CommonColorFactors.class, remap = false)
public abstract class SharedColorCacheMixin {

    @Unique
    private final SharedColors faetouched_fixes$views = new SharedColors();

    @ModifyReturnValue(method = {"didTickChange", "isDirty"}, at = @At("RETURN"))
    private boolean faetouched_fixes$everyView(boolean changed) {
        final int dimensions = ClientWorldLoader.getIsInitialized() ? ClientWorldLoader.getClientWorlds().size() : 1;
        return faetouched_fixes$views.mustRefresh(dimensions, PortalView.isBeingDrawn(), RenderStates.frameIndex) || changed;
    }
}
