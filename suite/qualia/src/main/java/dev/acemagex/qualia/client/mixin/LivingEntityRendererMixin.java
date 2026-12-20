package dev.acemagex.qualia.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.qualia.client.ClientLook;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Two wraps on the living renderer, each making the original call exactly once on every path, outside Qualia's
 * decision, which never throws (it switches itself off instead):
 * <ul>
 * <li>The colour route (api-sketch-0.6.md section 4; since 0.7.0 only the texture route's stand-in, api-sketch-0.7.md
 * section 2): on the one call that draws a living mob's base model; a throw from the model's own drawing passes through
 * untouched.</li>
 * <li>The texture route's swap (0.6 sketch section 18 b): on the one {@code getTextureLocation} call inside
 * {@code getRenderType}, whose answer the body, the see-through body and the glow outline are all drawn with.</li>
 * </ul>
 */
@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    private void qualia$tint(final EntityModel<?> model, final PoseStack pose, final VertexConsumer consumer, final int light, final int overlay, final int colour,
            final Operation<Void> original, @Local(argsOnly = true) final LivingEntity entity) {
        final ClientLook.TintCall call = ClientLook.tintFor(entity, consumer, colour);
        if (call == null) original.call(model, pose, consumer, light, overlay, colour);
        else original.call(model, pose, call.consumer(), light, overlay, call.colour());
    }

    @WrapOperation(method = "getRenderType(Lnet/minecraft/world/entity/LivingEntity;ZZZ)Lnet/minecraft/client/renderer/RenderType;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getTextureLocation(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/resources/ResourceLocation;"))
    private ResourceLocation qualia$recolour(final LivingEntityRenderer<?, ?> renderer, final Entity entity, final Operation<ResourceLocation> original) {
        final ResourceLocation texture = original.call(renderer, entity);
        return ClientLook.textureFor(entity, texture);
    }
}
