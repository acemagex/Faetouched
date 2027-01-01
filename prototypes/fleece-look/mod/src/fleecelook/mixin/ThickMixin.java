package fleecelook.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fleecelook.Thick;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.SheepFurLayer;
import net.minecraft.world.entity.animal.Sheep;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws one sheep's wool larger about the middle of its body, which lies 9 pixels down in the model. */
@Mixin(SheepFurLayer.class)
abstract class ThickMixin {

    private static final String RENDER = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/animal/Sheep;FFFFFF)V";

    @Inject(method = RENDER, at = @At("HEAD"))
    private void fleecelook$thicker(final PoseStack pose, final MultiBufferSource buffers, final int light, final Sheep sheep, final float a, final float b, final float c, final float d,
            final float e, final float f, final CallbackInfo ci) {
        if (sheep.getId() != Thick.id) return;
        pose.pushPose();
        pose.translate(0.0F, 9 / 16F, 0.0F);
        pose.scale(Thick.BY, Thick.BY, Thick.BY);
        pose.translate(0.0F, -9 / 16F, 0.0F);
    }

    @Inject(method = RENDER, at = @At("RETURN"))
    private void fleecelook$asItWas(final PoseStack pose, final MultiBufferSource buffers, final int light, final Sheep sheep, final float a, final float b, final float c, final float d,
            final float e, final float f, final CallbackInfo ci) {
        if (sheep.getId() == Thick.id) pose.popPose();
    }
}
