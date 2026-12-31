package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws flat things on a wall in full light: plates, pictures and words. A sheet has its middle at a point; from there it goes
 * to the right and down in metres, as a page does, and nearer to the reader.
 */
final class Ink {

    final Font font = Minecraft.getInstance().font;
    private final MultiBufferSource.BufferSource out = Minecraft.getInstance().renderBuffers().bufferSource();
    private final PoseStack pose = new PoseStack();
    private final Vec3 eye;

    Ink(final Matrix4f view, final Vec3 eye) {
        this.eye = eye;
        pose.mulPose(view);
    }

    /** What {@code drawing} draws lies about {@code middle}, for a reader who looks along {@code yaw}. */
    void sheet(final Vec3 middle, final float yaw, final Runnable drawing) {
        final Vec3 p = middle.subtract(eye);
        pose.pushPose();
        pose.translate(p.x, p.y, p.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.scale(1, -1, 1);
        drawing.run();
        pose.popPose();
    }

    void plate(final double x, final double y, final double u, final double v, final double near, final int colour) {
        final VertexConsumer c = out.getBuffer(RenderType.textBackground());
        corner(c, x, y, near, colour).setLight(LightTexture.FULL_BRIGHT);
        corner(c, x, v, near, colour).setLight(LightTexture.FULL_BRIGHT);
        corner(c, u, v, near, colour).setLight(LightTexture.FULL_BRIGHT);
        corner(c, u, y, near, colour).setLight(LightTexture.FULL_BRIGHT);
    }

    void image(final ResourceLocation of, final double x, final double y, final double u, final double v, final double near, final int colour) {
        final VertexConsumer c = out.getBuffer(RenderType.text(of));
        corner(c, x, y, near, colour).setUv(0, 0).setLight(LightTexture.FULL_BRIGHT);
        corner(c, x, v, near, colour).setUv(0, 1).setLight(LightTexture.FULL_BRIGHT);
        corner(c, u, v, near, colour).setUv(1, 1).setLight(LightTexture.FULL_BRIGHT);
        corner(c, u, y, near, colour).setUv(1, 0).setLight(LightTexture.FULL_BRIGHT);
    }

    private VertexConsumer corner(final VertexConsumer c, final double x, final double y, final double near, final int colour) {
        return c.addVertex(pose.last(), (float) x, (float) y, (float) near).setColor(colour);
    }

    /** Lines under one another from {@code y} down. {@code size} is that of one of the letters' points. */
    void words(final List<FormattedCharSequence> lines, final double x, final double y, final double near, final double size, final int colour, final boolean centred) {
        pose.pushPose();
        pose.translate(x, y, near);
        pose.scale((float) size, (float) size, (float) size);
        for (int i = 0; i < lines.size(); i++) {
            final FormattedCharSequence l = lines.get(i);
            font.drawInBatch(l, centred ? -font.width(l) / 2F : 0, i * (font.lineHeight + 1), colour, false, pose.last().pose(), out, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    void dry() {
        out.endBatch();
    }
}
