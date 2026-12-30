package dev.acemagex.stint.client.golem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.golem.Fares.Stance;
import dev.acemagex.stint.golem.Golem;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;

/** A placeholder: the game's own body in clay. It says nothing: how its work goes is read off its stance. */
final class GolemRenderer extends HumanoidMobRenderer<Golem, GolemModel> {

    private static final ResourceLocation CLAY = Stint.id("textures/entity/golem.png");
    /** Its eyes dark. */
    private static final ResourceLocation COLD = Stint.id("textures/entity/golem_cold.png");
    private static final float PIXEL = 1 / 16F;

    private final ItemRenderer items;

    GolemRenderer(final EntityRendererProvider.Context context) {
        super(context, new GolemModel(context.bakeLayer(ModelLayers.PLAYER)), 0.4F);
        items = context.getItemRenderer();
        addLayer(new RenderLayer<>(this) {
            @Override
            public void render(final PoseStack pose, final MultiBufferSource buffers, final int light, final Golem golem, final float walk, final float speed, final float partial, final float age, final float yaw, final float pitch) {
                if (golem.stance() == Stance.HOLDS) holds(golem, pose, buffers, light);
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(final Golem golem) {
        return golem.stance() == Stance.SLUMPS ? COLD : CLAY;
    }

    @Override
    protected void setupRotations(final Golem golem, final PoseStack pose, final float bob, final float yaw, final float partial, final float scale) {
        super.setupRotations(golem, pose, bob, yaw + golem.turned(partial), partial, scale);
    }

    @Override
    public void render(final Golem golem, final float yaw, final float partial, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        super.render(golem, yaw, partial, pose, buffers, light);
        if (golem.stance() == Stance.SEEKS) lacks(golem, golem.tickCount + partial, pose, buffers, light);
    }

    /** What it made, lying on both its hands (in the model's space: pixels, down is up). */
    private void holds(final Golem golem, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        pose.pushPose();
        pose.translate(0, 4 * PIXEL, -11 * PIXEL);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        pose.scale(0.7F, 0.7F, 0.7F);
        items.renderStatic(golem.shown(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, golem.level(), golem.getId());
        pose.popPose();
    }

    /** What is missing, faint over the chest. */
    private void lacks(final Golem golem, final float age, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        if (golem.shown().isEmpty()) return;
        pose.pushPose();
        pose.translate(golem.towards().getStepX(), 1.25 + 0.04 * Mth.sin(age * 0.1F), golem.towards().getStepZ());
        pose.mulPose(Axis.YP.rotationDegrees(age * 2));
        pose.scale(0.6F, 0.6F, 0.6F);
        items.renderStatic(golem.shown(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, Faint.through(buffers, 0.5F), golem.level(), golem.getId());
        pose.popPose();
    }
}
