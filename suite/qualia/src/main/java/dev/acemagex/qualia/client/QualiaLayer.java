package dev.acemagex.qualia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * The one layer Qualia adds to every {@code LivingEntityRenderer} (suite/qualia/docs/look-overlays-and-items.md): look files' overlays
 * (since 0.7.0 nothing else: the wash is gone, suite/qualia/docs/look-tints.md). Added unconditionally; it looks the files up at draw time.
 */
final class QualiaLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private final RenderLayerParent<T, M> parent;

    QualiaLayer(final RenderLayerParent<T, M> parent) {
        super(parent);
        this.parent = parent;
    }

    @Override
    public void render(final PoseStack pose, final MultiBufferSource buffers, final int light, final T entity, final float limbSwing, final float limbSwingAmount,
            final float partialTick, final float ageInTicks, final float netHeadYaw, final float headPitch) {
        ClientLook.layer(parent, getParentModel(), pose, buffers, light, entity);
    }
}
