package dev.acemagex.cantrip.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.cantrip.world.SpellBolt;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** A bolt as its spell's gem, always lit and from its first frame: the game's own renderer for thrown items hides one for its
 *  first two ticks near the camera. It is drawn from beside the hand and drifts onto its true way over its first blocks, since
 *  one that leaves the eye is a dot in the crosshair. */
final class BoltRenderer extends EntityRenderer<SpellBolt> {

    private static final double DRIFT = 4;
    private final ItemRenderer items;

    BoltRenderer(final EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
    }

    @Override
    public void render(final SpellBolt bolt, final float yaw, final float partialTick, final PoseStack pose, final MultiBufferSource buffers, final int light) {
        if (Ghosts.covers(bolt)) return;
        if (!bolt.getItem().isEmpty()) {
            final Vec3 way = bolt.getDeltaMovement();
            final float age = bolt.tickCount + partialTick;
            final float size = bolt.size();
            final double off = size * Math.max(0, 1 - age * way.length() / (DRIFT * size));
            final Vec3 side = way.cross(new Vec3(0, 1, 0));
            pose.pushPose();
            if (off > 0 && side.lengthSqr() > 1.0E-6) {
                final Vec3 hand = side.normalize().scale(0.35 * off);
                pose.translate(hand.x, -0.25 * off, hand.z);
            }
            pose.translate(0, 0.125 * size, 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.ZP.rotationDegrees(age * 25 % 360));
            pose.scale(0.6F * size, 0.6F * size, 0.6F * size);
            // As in a frame, about its own middle: on the ground an item stands above its place, and would circle as it turns.
            items.renderStatic(bolt.getItem(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, bolt.level(), bolt.getId());
            pose.popPose();
        }
        super.render(bolt, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(final SpellBolt bolt) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
