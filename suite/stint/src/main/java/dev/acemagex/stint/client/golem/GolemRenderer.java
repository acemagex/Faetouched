package dev.acemagex.stint.client.golem;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.golem.Golem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** A placeholder: the game's own body in clay. Who looks at it reads how its work goes. */
final class GolemRenderer extends HumanoidMobRenderer<Golem, HumanoidModel<Golem>> {

    private static final ResourceLocation CLAY = Stint.id("textures/entity/golem.png");

    GolemRenderer(final EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.4F);
    }

    @Override
    public ResourceLocation getTextureLocation(final Golem golem) {
        return CLAY;
    }

    @Override
    protected boolean shouldShowName(final Golem golem) {
        return golem == entityRenderDispatcher.crosshairPickEntity;
    }

    @Override
    protected void renderNameTag(final Golem golem, final Component name, final PoseStack pose, final MultiBufferSource buffers, final int light, final float partial) {
        super.renderNameTag(golem, golem.says().getString().isEmpty() ? name : golem.says(), pose, buffers, light, partial);
    }
}
