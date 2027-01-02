package dev.acemagex.wicket.client.flight;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.wicket.doorway.Outline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * The dark plates behind the names over heads. The letters leave behind how far away they are, the plates don't: so the castle's sky,
 * painted over a shader pack's finished picture, would take them away, and grey letters on a pale cloud can't be read. They are kept as
 * the game draws them, and laid on that sky again. The mist of a door that stands free in a world covers them in the same way, with a
 * pack and without. Whoever paints over them keeps a list of its own, for one picture at a time.
 */
public final class Plates {

    /** As far as the game's own stand out over the letters. */
    private static final float EDGE = 1, HIGH = 9;
    /** So much darker than in the game: the castle's clouds and a door's mist are brighter than what a name was made for. */
    private static final int DARKER = 2;
    /** How far away they are drawn, 1 being the sky: behind all land, and just before it. */
    private static final float FAR = 0.99999F;
    /** And before a door, as a share of their distance: just behind their own letters, which lie in the same plane. */
    private static final float BEHIND_THE_LETTERS = 1.005F;

    private record Plate(Matrix4f at, float left, float right, int colour) {

        int dark() {
            return Math.min(255, (colour >>> 24) * DARKER);
        }
    }

    private final List<Plate> kept = new ArrayList<>();

    /** @param wide the name's own width, in the measure of {@code at} */
    public void keep(final Matrix4f at, final int wide) {
        final int colour = (int) (Minecraft.getInstance().options.getBackgroundOpacity(0.25F) * 255) << 24;
        final int left = -wide / 2;
        kept.add(new Plate(new Matrix4f(at), left - EDGE, left + wide + EDGE, colour));
    }

    public void drop() {
        kept.clear();
    }

    /**
     * Over an opening that has just been drawn, where they are, and no farther than it reaches: beside it they are still there, and
     * would get twice as dark. With nothing but the picture's own lens, as the opening itself.
     *
     * @param opening its corners as the eye sees them
     * @param there   how much there is to be seen of it, 0 to 1
     */
    public void before(final Matrix4f view, final List<Vector3f> opening, final double there) {
        for (final Plate p : kept) {
            final Matrix4f at = new Matrix4f(view).mul(p.at);
            final List<Vector3f> part = Outline.within(List.of(corner(at, p.left, HIGH), corner(at, p.right, HIGH), corner(at, p.right, -EDGE), corner(at, p.left, -EDGE)), opening);
            if (part.isEmpty()) continue;
            final int colour = (int) (p.dark() * there) << 24;
            final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
            for (final Vector3f c : part) b.addVertex(c.x, c.y, c.z).setColor(colour);
            paint(b);
        }
    }

    private static Vector3f corner(final Matrix4f at, final float x, final float y) {
        return at.transformPosition(new Vector3f(x, y, 0)).mul(BEHIND_THE_LETTERS);
    }

    /** Only where nothing stands before the sky: on all else, and under the letters, they are still there. */
    void lay(final Matrix4f view, final Matrix4f projection) {
        if (kept.isEmpty()) return;
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (final Plate p : kept) {
            final int dark = p.dark() << 24 | p.colour & 0xFFFFFF;
            b.addVertex(p.at, p.left, HIGH, 0).setColor(dark);
            b.addVertex(p.at, p.right, HIGH, 0).setColor(dark);
            b.addVertex(p.at, p.right, -EDGE, 0).setColor(dark);
            b.addVertex(p.at, p.left, -EDGE, 0).setColor(dark);
        }
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        final Matrix4f far = new Matrix4f(projection);
        far.m02(FAR * far.m03()).m12(FAR * far.m13()).m22(FAR * far.m23()).m32(FAR * far.m33());
        RenderSystem.setProjectionMatrix(far, VertexSorting.DISTANCE_TO_ORIGIN);
        paint(b);
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void paint(final BufferBuilder b) {
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GlConst.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }
}
