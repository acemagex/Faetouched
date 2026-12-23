package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.faetouched.fixes.fix.immersiveportals.PortalView;
import net.faetouched.fixes.fix.immersiveportals.PortalVisuals;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tells Flywheel and Create that Flywheel is not available in a view through a portal, so Create's ordinary renderers
 * draw there. Flywheel's engine serves one view a frame, and its shaders do not cut off at the portal's plane.
 *
 * <p>The approach is Immersive Portals CE's; Apache License 2.0, see META-INF/licenses/immersive_portals.txt.
 */
@Mixin(targets = "dev.engine_room.flywheel.impl.visualization.VisualizationManagerImpl", remap = false)
public abstract class VisualizationManagerMixin {

    @ModifyReturnValue(method = "supportsVisualization", at = @At("RETURN"))
    private static boolean faetouched_fixes$notThroughPortals(boolean supported) {
        return supported && !PortalView.isBeingDrawn();
    }

    @ModifyExpressionValue(method = "supportsVisualization", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/Minecraft;level:Lnet/minecraft/client/multiplayer/ClientLevel;"))
    private static ClientLevel faetouched_fixes$playersLevelOnWorkers(ClientLevel current) {
        return PortalVisuals.playersLevel(current);
    }
}
