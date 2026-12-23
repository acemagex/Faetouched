package net.faetouched.fixes.mixin.immersiveportals;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.tr7zw.entityculling.access.Cullable;
import net.faetouched.fixes.fix.immersiveportals.PortalView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Entity Culling keeps one answer per entity, worked out from the player's own eyes, so what a wall hides from the
 * player was missing through a portal too. An entity a portal shows is marked visible, which Entity Culling itself
 * keeps for one second; the mark also lets the entity move again. The low priority puts this ahead of its own check.
 */
@Mixin(value = LevelRenderer.class, priority = 500)
public abstract class CulledEntityMixin {

    @Inject(method = "renderEntity", at = @At("HEAD"))
    private void faetouched_fixes$showThroughPortal(Entity entity, double camX, double camY, double camZ,
                                                    float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                                                    CallbackInfo ci) {
        if (PortalView.isBeingDrawn()) {
            ((Cullable) entity).setCulled(false);
        }
    }
}
