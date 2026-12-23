package net.faetouched.fixes.mixin.immersiveportals;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.engine_room.flywheel.lib.visualization.VisualizationHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Keeps machines in a chunk's list of things to draw. When a chunk is built Flywheel takes each machine and answers
 * true, and the chunk forgets it, though the same chunk may be seen through a portal, where Flywheel does not draw.
 * {@link BlockEntityDispatcherMixin} leaves them out of the player's own view instead.
 *
 * <p>The approach is Immersive Portals CE's; Apache License 2.0, see META-INF/licenses/immersive_portals.txt.
 */
@Mixin(value = VisualizationHelper.class, remap = false)
public abstract class VisualizationHelperMixin {

    @ModifyReturnValue(method = "tryAddBlockEntity", at = @At("RETURN"))
    private static boolean faetouched_fixes$keepListed(boolean takenByFlywheel) {
        return false;
    }
}
