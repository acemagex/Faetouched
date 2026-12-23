package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qouteall.imm_ptl.core.ClientWorldLoader;
import qouteall.imm_ptl.core.render.context_management.WorldRenderInfo;

/**
 * Lets a client world be created while a portal is being drawn. Immersive Portals cancels
 * {@code LevelRenderer.allChanged} during portal drawing, to stop needless reloads, but a portal seen through another
 * portal may show a dimension the client has no world for yet, and that world's first {@code allChanged} is what
 * creates its section dispatcher: the game then stopped on a null one in {@code MyGameRenderer}.
 *
 * <p>The rule (no cancelling while a world is being created) is the one Immersive Portals CE uses, applied here from
 * outside; Apache License 2.0, see META-INF/licenses/immersive_portals.txt.
 */
@Mixin(value = WorldRenderInfo.class, remap = false)
public abstract class WorldRenderInfoMixin {

    @ModifyReturnValue(method = "isRendering", at = @At("RETURN"))
    private static boolean faetouched_fixes$notWhileCreatingAWorld(boolean rendering) {
        return rendering && !ClientWorldLoader.getIsCreatingClientWorld();
    }
}
