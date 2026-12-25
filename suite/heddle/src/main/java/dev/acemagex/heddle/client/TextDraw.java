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
    static final double SHEET = Layer.FILL.lift() + 0.002;
    static final double LETTERS = SHEET + 0.004;
    private TextDraw() {
    }

    static TextLayout<FormattedCharSequence> layout(final Font font, final Drawing.Text t) {
        return TextLayout.of(t, font::split, font::width, FormattedCharSequence.EMPTY);
    }

    /** Where a text is, by its anchor's frame: its pose's offset and turn. The pose's pivot is not used. */
    static AnchorFrame.Frame posed(final AnchorFrame.Frame anchor, final Drawing.Text t) {
        return AnchorFrames.posed(anchor, t.pose().offset(), t.pose().rotation());
    }

    /** Whether {@code eye} is in front of a text: from behind there is nothing to see. */
    static boolean faces(final AnchorFrame.Frame posed, final Vec3 eye) {
        return AnchorFrames.toLocal(posed, eye).y > 0;
    }

    /** The middle of a text in the world: what it is as far as, whatever its height. */
    static Vec3 middle(final AnchorFrame.Frame posed, final Drawing.Text t, final TextLayout<?> laid) {
        final double k = TextLayout.pixel(t) * t.pose().scale();
        return AnchorFrames.toWorld(posed, new Vec3((laid.left() + laid.right()) / 2 * k, 0, laid.bottom() / 2 * k));
    }

    /** Whether a colour shows at all: the game's text shaders drop a pixel under an alpha of 0.1. */
    private static boolean shows(final int argb) {
        return argb >>> 24 >= CutShapes.FAINTEST;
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
    static void draw(final Font font, final PoseStack pose, final MultiBufferSource to, final AnchorFrame.Frame posed, final Drawing.Text t,
                     final TextLayout<FormattedCharSequence> laid, final RenderType backing, final Vec3 cam) {
        if (shows(t.backing())) {
            pose.pushPose();
            place(pose, posed, t, SHEET, cam);
            final Matrix4f m = pose.last().pose();
            final VertexConsumer sheet = to.getBuffer(backing);
            for (final float[] c : corners(laid.left(), 0, laid.right(), laid.bottom())) {
                sheet.addVertex(m, c[0], c[1], 0).setColor(t.backing()).setLight(LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
        if (!shows(t.argb())) return;
        pose.pushPose();
        place(pose, posed, t, LETTERS, cam);
        final Matrix4f m = pose.last().pose();
        for (final TextLayout.Row<FormattedCharSequence> row : laid.rows()) {
            font.drawInBatch(row.words(), row.x(), row.y(), t.argb(), false, m, to, Font.DisplayMode.POLYGON_OFFSET, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /** The place a text takes, for the picture that is cut out of the outlines of blocks' faces: its sheet, or each row's box; what is too faint to see cuts nothing. */
    static void picture(final PoseStack pose, final VertexConsumer out, final AnchorFrame.Frame posed, final Drawing.Text t, final TextLayout<?> laid, final Vec3 cam) {
        pose.pushPose();
        place(pose, posed, t, SHEET, cam);
        final Matrix4f m = pose.last().pose();
        if (shows(t.backing())) {
            for (final float[] c : corners(laid.left(), 0, laid.right(), laid.bottom())) out.addVertex(m, c[0], c[1], 0).setColor(t.backing());
        } else {
            for (final TextLayout.Row<?> row : laid.rows()) {
                for (final float[] c : corners(row.x(), row.y(), row.x() + row.wide(), row.y() + TextLayout.ROW)) out.addVertex(m, c[0], c[1], 0).setColor(t.argb());
            }
        }
        pose.popPose();
    }

    /** A box's corners in the order the game writes a letter's: down the left side, then up the right. Seen from behind it is culled, as letters are. */
    static float[][] corners(final float x0, final float y0, final float x1, final float y1) {
        return new float[][] {{x0, y0}, {x0, y1}, {x1, y1}, {x1, y0}};
    }
}
