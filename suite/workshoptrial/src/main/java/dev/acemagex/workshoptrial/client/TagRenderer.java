package dev.acemagex.workshoptrial.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.workshoptrial.TrialEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The other way to show the words: in the world, beside the part, turned to the player. Drawn with the block entities, so a
 *  shader pack treats it as it treats a name over a creature. */
final class TagRenderer implements BlockEntityRenderer<TrialEntity> {

    private static final float SCALE = 0.009F;

    private final Font font;

    TagRenderer(final Font font) {
        this.font = font;
    }

    @Override
    public void render(final TrialEntity be, final float partial, final PoseStack poses, final MultiBufferSource buffers, final int light, final int overlay) {
        final List<Component> lines = TrialClient.lines;
        if (!TrialClient.tag || lines.isEmpty() || !be.getBlockPos().equals(TrialClient.lookedAt)) return;
        final Optional<Vec3> at = TrialClient.partOf(be);
        if (at.isEmpty()) return;
        final Minecraft mc = Minecraft.getInstance();
        final double y = TrialClient.tallPart() && mc.player != null ? mc.player.getEyePosition(partial).y - be.getBlockPos().getY() - 0.1 : at.get().y;
        poses.pushPose();
        poses.translate(at.get().x, y, at.get().z);
        poses.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poses.translate(0.28, 0, 0.1);
        poses.scale(SCALE, -SCALE, SCALE);
        // The backing first, then the words a little nearer: at one depth a shader pack lets the backing eat letters.
        for (int i = 0; i < lines.size(); i++) {
            font.drawInBatch(Component.literal(" ".repeat(Math.ceilDiv(font.width(lines.get(i)), font.width(" ")))), 0, i * 10 - lines.size() * 5, 0xFFFFFFFF, false, poses.last().pose(), buffers, Font.DisplayMode.NORMAL, 0xA0000000, LightTexture.FULL_BRIGHT);
        }
        poses.translate(0, 0, 1);
        for (int i = 0; i < lines.size(); i++) {
            font.drawInBatch(lines.get(i), 0, i * 10 - lines.size() * 5, 0xFFFFFFFF, false, poses.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        poses.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(final TrialEntity be) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(final TrialEntity be) {
        return new AABB(be.getBlockPos()).inflate(3);
    }
}
