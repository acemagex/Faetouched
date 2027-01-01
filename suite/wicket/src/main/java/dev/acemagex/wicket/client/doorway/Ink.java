package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.acemagex.wicket.doorway.Bubble;
import dev.acemagex.wicket.doorway.Feel;
import dev.acemagex.wicket.doorway.Gilt;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws see-through things in the air, in full light: balls, plates, pictures and words. A sheet has its middle at a point; from
 * there it goes to the right and down in metres, as a page does, and nearer to the reader. What is drawn later lies on top, so
 * the far things come first.
 */
final class Ink {

    /** The game's shaders throw away whatever is less than a tenth there. */
    private static final double LEAST = 0.1;
    /** What lies about a light letter. A dark one, on a light plate, has nothing about it. */
    private static final int EDGE = 0x101018, EDGED_FROM = 0x60;
    /**
     * What plain colours are drawn with. The game has a kind of its own for them, but with a shader pack nothing of that kind is
     * seen once the pack's picture is done, while pictures and words are.
     */
    private static final ResourceLocation PLAIN = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** What fades away into nothing: a shader of our own that throws no faint point away. It hides nothing that is drawn after it. Null if the game couldn't load it. */
    static ShaderInstance soft;
    private static final RenderType SOFT = RenderType.create("wicket_soft", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, false,
            RenderType.CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(() -> soft)).setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.NO_CULL).setWriteMaskState(RenderStateShard.COLOR_WRITE).createCompositeState(false));
    /** A ball's rings from its middle to its end, and its pieces round. */
    private static final int RINGS = 16, ROUND = 40;
    /** A band's pieces round, a whole number of them from each corner to the next. */
    private static final int PIECES = 64;

    /**
     * Of our own: in the game's there may still be the castle's own things that are not drawn yet, since Iris gathers them all, and with
     * ours they would be drawn as if the eye looked straight ahead.
     */
    private static final MultiBufferSource.BufferSource OUT = MultiBufferSource.immediate(new ByteBufferBuilder(RenderType.SMALL_BUFFER_SIZE));

    final Font font = Minecraft.getInstance().font;
    private final PoseStack pose = new PoseStack();
    final Vec3 eye;
    /** What is being drawn. Null for words, which take more than one kind, and at the beginning. */
    private RenderType now;

    Ink(final Matrix4f view, final Vec3 eye) {
        this.eye = eye;
        pose.mulPose(view);
    }

    /** A colour with so much of its strength, 0 to 1. */
    static int faint(final int colour, final double there) {
        return FastColor.ARGB32.color((int) Math.round(FastColor.ARGB32.alpha(colour) * Math.clamp(there, 0, 1)), colour);
    }

    static int between(final double k, final int from, final int to) {
        return FastColor.ARGB32.lerp((float) Math.clamp(k, 0, 1), from, to);
    }

    /** What {@code drawing} draws lies about {@code middle}, for a reader who looks along {@code yaw}. */
    void sheet(final Vec3 middle, final float yaw, final Runnable drawing) {
        sheet(middle, yaw, 0, 1, drawing);
    }

    /** The same, larger or smaller, and turned about its level middle line by {@code lean} degrees: above 0 it faces the floor. */
    void sheet(final Vec3 middle, final float yaw, final double lean, final double size, final Runnable drawing) {
        if (size < 1e-3) return;
        final Vec3 p = middle.subtract(eye);
        pose.pushPose();
        pose.translate(p.x, p.y, p.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.mulPose(Axis.XP.rotationDegrees((float) lean));
        final float s = (float) size;
        pose.scale(s, -s, s);
        drawing.run();
        pose.popPose();
    }

    /**
     * A bubble of glass: see-through in its middle, denser towards its rim and gone at the end of that, with a shine where the light
     * comes from. A ball looks the same from everywhere, so it is drawn as a disc that faces the eye.
     */
    void ball(final Vec3 middle, final double size, final int core, final int rim, final int shine) {
        final double ball = size * Feel.AROUND, far = eye.distanceTo(middle);
        if (soft == null || ball < 1e-3 || far < ball * 1.01) return;
        final Vec3 to = eye.subtract(middle).scale(1 / far), across = new Vec3(to.z, 0, -to.x);
        final Vec3 right = across.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : across.normalize(), up = to.cross(right);
        // the ball's own edge, as the eye sees it, lies a little nearer than its middle
        final double wide = ball * far / Math.sqrt(far * far - ball * ball);
        final VertexConsumer c = begin(SOFT);
        for (int i = 0; i < RINGS; i++) {
            for (int j = 0; j < ROUND; j++) {
                for (final int[] at : new int[][] {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}}) {
                    final double k = (double) at[0] / RINGS, about = 2 * Math.PI * at[1] / ROUND;
                    final Vec3 aside = right.scale(k * Math.cos(about)).add(up.scale(k * Math.sin(about)));
                    final double light = Math.max(0, aside.add(to.scale(Math.sqrt(1 - k * k))).dot(LIGHT));
                    final int colour = faint(between(Math.pow(light, 24), between(Bubble.rim(k), core, rim), shine), Bubble.there(k));
                    final Vec3 p = middle.add(aside.scale(wide)).subtract(eye);
                    c.addVertex(pose.last(), (float) p.x, (float) p.y, (float) p.z).setColor(colour);
                }
            }
        }
    }

    private static final Vec3 LIGHT = new Vec3(-0.35, 0.65, 0.65).normalize();

    /**
     * A band about the middle, from a square with half this side to a larger one. The colours at its inner and at its outer edge are
     * asked for all the way round, from 0 to 1: from the middle of the lower edge to the right, up and on.
     */
    void band(final double from, final double to, final double near, final DoubleToIntFunction inner, final DoubleToIntFunction outer) {
        if (soft == null) return;
        final VertexConsumer c = begin(SOFT);
        for (int i = 0; i < PIECES; i++) {
            final double a = (double) i / PIECES, b = (double) (i + 1) / PIECES;
            round(c, a, from, near, inner.applyAsInt(a));
            round(c, a, to, near, outer.applyAsInt(a));
            round(c, b, to, near, outer.applyAsInt(b));
            round(c, b, from, near, inner.applyAsInt(b));
        }
    }

    private void round(final VertexConsumer c, final double round, final double half, final double near, final int colour) {
        corner(c, half * Gilt.x(round), -half * Gilt.up(round), near, colour);
    }

    void plate(final double x, final double y, final double u, final double v, final double near, final int colour) {
        four(x, y, x, v, u, v, u, y, near, colour);
    }

    /** An arrow to the left with a shaft, in two pieces that touch. */
    void back(final double half, final double near, final int colour) {
        final double thick = half * 0.2;
        four(-half, 0, -half * 0.1, half * 0.75, -half * 0.1, -half * 0.75, -half, 0, near, colour);
        plate(-half * 0.1, -thick, half, thick, near, colour);
    }

    /** Its corners against the clock: the point, then the foot from left to right. {@code up} is -1 for one that points down. */
    void arrow(final double half, final int up, final double near, final int colour) {
        final double tip = -half * 0.8 * up, foot = -tip;
        if (up > 0) four(0, tip, -half, foot, half, foot, 0, tip, near, colour);
        else four(0, tip, half, foot, -half, foot, 0, tip, near, colour);
    }

    private void four(final double x, final double y, final double x1, final double y1, final double x2, final double y2, final double x3, final double y3, final double near, final int colour) {
        if (FastColor.ARGB32.alpha(colour) < LEAST * 255) return;
        final VertexConsumer c = begin(RenderType.text(PLAIN));
        corner(c, x, y, near, colour).setUv(0.5F, 0.5F).setLight(LightTexture.FULL_BRIGHT);
        corner(c, x1, y1, near, colour).setUv(0.5F, 0.5F).setLight(LightTexture.FULL_BRIGHT);
        corner(c, x2, y2, near, colour).setUv(0.5F, 0.5F).setLight(LightTexture.FULL_BRIGHT);
        corner(c, x3, y3, near, colour).setUv(0.5F, 0.5F).setLight(LightTexture.FULL_BRIGHT);
    }

    void image(final ResourceLocation of, final double x, final double y, final double u, final double v, final double near, final int colour) {
        image(of, x, y, u, v, near, colour, 0, 1);
    }

    /** The part of a picture between these two heights in it, as shares: {@code top} comes to lie at {@code y}. */
    void image(final ResourceLocation of, final double x, final double y, final double u, final double v, final double near, final int colour, final float top, final float foot) {
        if (FastColor.ARGB32.alpha(colour) < LEAST * 255) return;
        final VertexConsumer c = begin(RenderType.text(of));
        corner(c, x, y, near, colour).setUv(0, top).setLight(LightTexture.FULL_BRIGHT);
        corner(c, x, v, near, colour).setUv(0, foot).setLight(LightTexture.FULL_BRIGHT);
        corner(c, u, v, near, colour).setUv(1, foot).setLight(LightTexture.FULL_BRIGHT);
        corner(c, u, y, near, colour).setUv(1, top).setLight(LightTexture.FULL_BRIGHT);
    }

    private VertexConsumer corner(final VertexConsumer c, final double x, final double y, final double near, final int colour) {
        return c.addVertex(pose.last(), (float) x, (float) y, (float) near).setColor(colour);
    }

    /** How high so many lines are. */
    double high(final int lines, final double size) {
        return lines * (font.lineHeight + 1) * size;
    }

    double wide(final List<FormattedCharSequence> lines, final double size) {
        return lines.stream().mapToInt(font::width).max().orElse(0) * size;
    }

    /**
     * Lines under one another from {@code y} down. {@code size} is that of one of the letters' points. A light letter has a dark edge, as on
     * a glowing sign, so that it can also be read before a lantern or a bright world.
     *
     * @param side where they stand to {@code x}: 1 right of it, -1 left of it, 0 about it
     */
    void words(final List<FormattedCharSequence> lines, final double x, final double y, final double near, final double size, final int colour, final int side) {
        if (FastColor.ARGB32.alpha(colour) < LEAST * 255) return;
        if (now != null) dry();
        final boolean light = FastColor.ARGB32.green(colour) >= EDGED_FROM;
        pose.pushPose();
        pose.translate(x, y, near);
        pose.scale((float) size, (float) size, (float) size);
        for (int i = 0; i < lines.size(); i++) {
            final FormattedCharSequence l = lines.get(i);
            final float from = font.width(l) * (side - 1) / 2F, down = i * (font.lineHeight + 1);
            if (light) font.drawInBatch8xOutline(l, from, down, colour, colour & 0xFF000000 | EDGE, pose.last().pose(), OUT, LightTexture.FULL_BRIGHT);
            else font.drawInBatch(l, from, down, colour, false, pose.last().pose(), OUT, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /** At most so many lines; what doesn't fit ends in three points. */
    List<FormattedCharSequence> cut(final Component c, final int wide, final int most) {
        final List<FormattedText> l = font.getSplitter().splitLines(c, wide, Style.EMPTY);
        if (l.size() <= most) return font.split(c, wide);
        final List<FormattedText> r = new ArrayList<>(l.subList(0, most));
        final String points = "...", last = r.removeLast().getString();
        r.add(FormattedText.of(font.plainSubstrByWidth(last, wide - font.width(points)).stripTrailing() + points));
        return Language.getInstance().getVisualOrder(r);
    }

    /**
     * What was drawn before goes to the screen before another kind begins. The game does so by itself, but ImmediatelyFast gathers
     * everything and draws one kind after the other, in an order of its own: then a dark plate behind a picture lies over the gold about it.
     */
    private VertexConsumer begin(final RenderType kind) {
        if (kind != now) dry();
        now = kind;
        return OUT.getBuffer(kind);
    }

    /** All of it is on the screen. */
    void dry() {
        now = null;
        OUT.endBatch();
    }
}
