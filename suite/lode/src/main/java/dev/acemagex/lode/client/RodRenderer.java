package dev.acemagex.lode.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.acemagex.lode.Lode;
import dev.acemagex.lode.rod.DowseState;
import dev.acemagex.lode.rod.RodAim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * The rods in first person (B-173; suite/lode/README.md, "The dowsing rod"). With the rod in the main hand and the off
 * hand empty, both arms are drawn in the pose vanilla gives a map held in both hands, at level gaze
 * ({@code ItemInHandRenderer.renderTwoHandedMap} with its tilt fixed at 1), each fist holding one L-shaped rod
 * ({@link #HELD}) whose long arm points ahead, level. Otherwise the hand holding the rod draws its one arm and rod. Each
 * rod turns about its upright handle toward the bearing of the vein the server named ({@link DowseState}), eased; with
 * none it points ahead and sways a little; over the vein the two swing inward and cross.
 */
public final class RodRenderer {

    /** The held rod's model, {@code assets/lode/models/item/dowsing_rod_held.json} (a placeholder by script). */
    public static final ModelResourceLocation HELD =
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("lode", "item/dowsing_rod_held"));

    /** Where a fist holds its rod, in the hand's view space (x right, y up, -z ahead): the right hand's; the left mirrors it. */
    static final float HAND_X = 0.34F, HAND_Y = -0.42F, HAND_Z = -0.62F;
    /** The held model's scale: its long arm of 16.5 model pixels is then about 0.62 long. */
    static final float SCALE = 0.6F;
    /** How quickly the rods follow (per second, as the rate of an exponential ease). */
    static final float EASE = 6.0F;

    private static float rightAngle, leftAngle;
    private static long lastNanos;

    private RodRenderer() {
    }

    static void onRenderHand(final RenderHandEvent event) {
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }
        final ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        final boolean mainRod = main.is(Lode.DOWSING_ROD.get()), offRod = off.is(Lode.DOWSING_ROD.get());
        final HumanoidArm mainArm = player.getMainArm();
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            if (!mainRod) {
                return;
            }
            event.setCanceled(true);
            if (off.isEmpty()) {
                draw(event, mc, player, main, true, true);
            } else {
                draw(event, mc, player, main, mainArm == HumanoidArm.RIGHT, mainArm == HumanoidArm.LEFT);
            }
        } else {
            if (!offRod) {
                return;
            }
            event.setCanceled(true);
            draw(event, mc, player, off, mainArm == HumanoidArm.LEFT, mainArm == HumanoidArm.RIGHT);
        }
    }

    private static void draw(final RenderHandEvent event, final Minecraft mc, final LocalPlayer player, final ItemStack stack,
                             final boolean right, final boolean left) {
        steer(player, event.getPartialTick());
        final PoseStack pose = event.getPoseStack();
        final MultiBufferSource buffers = event.getMultiBufferSource();
        final int light = event.getPackedLight();
        pose.pushPose();
        pose.translate(0.0F, event.getEquipProgress() * -1.2F, 0.0F);
        if (!player.isInvisible()) {
            // the arms: renderTwoHandedMap's transform at level gaze (tilt 1), then renderMapHand's per arm
            pose.pushPose();
            pose.translate(0.0F, 0.04F - 0.5F, -0.72F);
            pose.mulPose(Axis.XP.rotationDegrees(-85.0F));
            pose.mulPose(Axis.YP.rotationDegrees(90.0F));
            final PlayerRenderer renderer = (PlayerRenderer) mc.getEntityRenderDispatcher().<AbstractClientPlayer>getRenderer(player);
            if (right) {
                arm(pose, buffers, light, renderer, player, HumanoidArm.RIGHT);
            }
            if (left) {
                arm(pose, buffers, light, renderer, player, HumanoidArm.LEFT);
            }
            pose.popPose();
        }
        final BakedModel model = mc.getModelManager().getModel(HELD);
        if (right) {
            rod(mc, pose, buffers, light, stack, model, 1.0F, rightAngle);
        }
        if (left) {
            rod(mc, pose, buffers, light, stack, model, -1.0F, leftAngle);
        }
        pose.popPose();
    }

    /** One arm, as {@code ItemInHandRenderer.renderMapHand} draws it. */
    private static void arm(final PoseStack pose, final MultiBufferSource buffers, final int light, final PlayerRenderer renderer,
                            final AbstractClientPlayer player, final HumanoidArm arm) {
        final float f = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(92.0F));
        pose.mulPose(Axis.XP.rotationDegrees(45.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(f * -41.0F));
        pose.translate(f * 0.3F, -1.1F, 0.45F);
        if (arm == HumanoidArm.RIGHT) {
            renderer.renderRightHand(pose, buffers, light, player);
        } else {
            renderer.renderLeftHand(pose, buffers, light, player);
        }
        pose.popPose();
    }

    /** One rod at the fist on side {@code f} (1 right, -1 left), turned {@code angle} degrees (positive: its tip to the left). */
    private static void rod(final Minecraft mc, final PoseStack pose, final MultiBufferSource buffers, final int light,
                            final ItemStack stack, final BakedModel model, final float f, final float angle) {
        pose.pushPose();
        // the left rod a hair lower, so crossed rods do not fight for the same pixels
        pose.translate(f * HAND_X, HAND_Y + (f < 0 ? -0.01F : 0.0F), HAND_Z);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(0.0F, 0.5F, 0.0F);
        mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    /** Moves both rods' angles toward where they should point this frame. */
    private static void steer(final LocalPlayer player, final float partialTick) {
        final long now = System.nanoTime();
        final float dt = lastNanos == 0 ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0e9F);
        lastNanos = now;
        // B-180: the angles come from RodAim, common code the server's test judges; here they are only eased and drawn
        final Vec3 at = player.getPosition(partialTick);
        final float[] want = RodAim.want(DowseState.get(), at.x, at.y, at.z, player.getViewYRot(partialTick), now / 1.0e9);
        final float k = 1.0F - (float) Math.exp(-EASE * dt);
        rightAngle += (want[0] - rightAngle) * k;
        leftAngle += (want[1] - leftAngle) * k;
    }
}
