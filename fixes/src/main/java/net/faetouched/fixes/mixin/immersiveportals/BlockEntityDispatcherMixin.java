package net.faetouched.fixes.mixin.immersiveportals;

import com.mojang.blaze3d.vertex.PoseStack;
import net.faetouched.fixes.fix.immersiveportals.PortalVisuals;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Leaves out what Flywheel draws when a view is drawn, now that {@link VisualizationHelperMixin} keeps it listed.
 *
 * <p>The approach is Immersive Portals CE's; Apache License 2.0, see META-INF/licenses/immersive_portals.txt.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityDispatcherMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void faetouched_fixes$leaveToFlywheel(BlockEntity blockEntity, float partialTick, PoseStack poseStack,
                                                  MultiBufferSource buffers, CallbackInfo ci) {
        if (PortalVisuals.drawnByFlywheel(blockEntity)) {
            ci.cancel();
        }
    }
}
