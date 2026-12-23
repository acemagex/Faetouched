package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Drawing a text of a scene (0.25.0) as the game draws a text display: a sheet of the game's text background, then the
 * letters, in the game's own types, so that a shader pack treats both as it treats those. The letters are written after
 * the sheet has been drawn and stand a little nearer: at one depth a shader pack lets the sheet eat letters (found by
 * Helve's trial). Client thread. Internal.
 */
final class TextDraw {

    /** The sheet lies above every {@link Layer}, and the letters above the sheet, in blocks. */
    private static final double SHEET = Layer.FILL.lift() + 0.002;
    private static final double LETTERS = SHEET + 0.004;
    /** The game's font draws a colour of less alpha than this as if it had none missing. */
    private static final int LEAST_ALPHA = 4;

    private TextDraw() {
    }

    static TextLayout<FormattedCharSequence> layout(final Font font, final Drawing.Text t) {
        return TextLayout.of(t, font::split, font::width, FormattedCharSequence.EMPTY);
    }

    /** Where a text is, by its anchor's frame: its pose's offset and turn. The pose's pivot is not used. */
    static AnchorFrame.Frame posed(final AnchorFrame.Frame anchor, final Drawing.Text t) {
        return AnchorFrames.posed(anchor, t.pose().offset(), t.pose().rotation());
    }

    /**
     * Turns a pose stack at the camera to a text's pixels: x along the frame's x, y (down, as the font has it) along its z,
     * and the font's depth out of the page, {@code lift} blocks above it.
     */
    static void place(final PoseStack pose, final AnchorFrame.Frame posed, final Drawing.Text t, final double lift, final Vec3 cam) {
        final Vec3 at = AnchorFrames.toWorld(posed, new Vec3(0, lift, 0)).subtract(cam);
        final float k = TextLayout.pixel(t) * t.pose().scale();
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(posed.rotation());
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(k, k, -k);
    }

    /** Draws a text; {@code to} draws what waits in it whenever the type changes. */
    static void draw(final Font font, final PoseStack pose, final MultiBufferSource to, final AnchorFrame.Frame posed, final Drawing.Text t, final Vec3 cam) {
        final TextLayout<FormattedCharSequence> laid = layout(font, t);
        if (t.backing() >>> 24 != 0) {
            pose.pushPose();
            place(pose, posed, t, SHEET, cam);
            final Matrix4f m = pose.last().pose();
            final VertexConsumer sheet = to.getBuffer(RenderType.textBackground());
            for (final float[] c : corners(laid.left(), 0, laid.right(), laid.bottom())) {
                sheet.addVertex(m, c[0], c[1], 0).setColor(t.backing()).setLight(LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
        if (t.argb() >>> 24 < LEAST_ALPHA) return;
        pose.pushPose();
        place(pose, posed, t, LETTERS, cam);
        final Matrix4f m = pose.last().pose();
        for (final TextLayout.Row<FormattedCharSequence> row : laid.rows()) {
            font.drawInBatch(row.words(), row.x(), row.y(), t.argb(), false, m, to, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /** The place a text takes, for the picture that is cut out of the outlines of blocks' faces: its sheet, or each row's box. */
    static void picture(final Font font, final PoseStack pose, final VertexConsumer out, final AnchorFrame.Frame posed, final Drawing.Text t, final Vec3 cam) {
        final TextLayout<FormattedCharSequence> laid = layout(font, t);
        pose.pushPose();
        place(pose, posed, t, SHEET, cam);
        final Matrix4f m = pose.last().pose();
        if (t.backing() >>> 24 != 0) {
            for (final float[] c : corners(laid.left(), 0, laid.right(), laid.bottom())) out.addVertex(m, c[0], c[1], 0).setColor(0xFFFFFFFF);
        } else {
            for (final TextLayout.Row<FormattedCharSequence> row : laid.rows()) {
                for (final float[] c : corners(row.x(), row.y(), row.x() + row.wide(), row.y() + TextLayout.ROW)) out.addVertex(m, c[0], c[1], 0).setColor(0xFFFFFFFF);
            }
        }
        pose.popPose();
    }

    /** A box's corners in the order the game writes a letter's: down the left side, then up the right. Seen from behind it is culled, as letters are. */
    private static float[][] corners(final float x0, final float y0, final float x1, final float y1) {
        return new float[][] {{x0, y0}, {x0, y1}, {x1, y1}, {x1, y0}};
    }
}
