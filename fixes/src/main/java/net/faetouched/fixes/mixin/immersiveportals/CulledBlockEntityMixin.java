package net.faetouched.fixes.mixin.immersiveportals;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tr7zw.entityculling.access.Cullable;
import net.faetouched.fixes.fix.immersiveportals.PortalView;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@link CulledEntityMixin} for chests, signs, machines and other block entities. */
@Mixin(value = BlockEntityRenderDispatcher.class, priority = 500)
public abstract class CulledBlockEntityMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void faetouched_fixes$showThroughPortal(BlockEntity blockEntity, float partialTick, PoseStack poseStack,
                                                    MultiBufferSource buffers, CallbackInfo ci) {
        if (PortalView.isBeingDrawn()) {
            ((Cullable) blockEntity).setCulled(false);
        }
    }
}
