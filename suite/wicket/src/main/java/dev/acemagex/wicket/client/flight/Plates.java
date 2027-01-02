package dev.acemagex.wicket.client.flight;

import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/**
 * The dark plates behind the names over heads. The letters leave behind how far away they are, the plates don't: so the castle's sky,
 * painted over a shader pack's finished picture, would take them away, and grey letters on a pale cloud can't be read. They are kept as
 * the game draws them, and laid on that sky again.
 */
final class Plates {

    /** As far as the game's own stand out over the letters. */
    private static final float EDGE = 1, HIGH = 9;
    /** So much darker than in the game: the castle's clouds are brighter than any night sky that a name was made for. */
    private static final int DARKER = 2;
    /** How far away they are drawn, 1 being the sky: behind all land, and just before it. */
    private static final float FAR = 0.99999F;

    private record Plate(Matrix4f at, float left, float right, int colour) {
    }

    private static final List<Plate> KEPT = new ArrayList<>();

    private Plates() {
    }

    /** @param wide the name's own width, in the measure of {@code at} */
    static void keep(final Matrix4f at, final int wide, final int colour) {
        final int left = -wide / 2;
        KEPT.add(new Plate(new Matrix4f(at), left - EDGE, left + wide + EDGE, colour));
    }

    static void drop() {
        KEPT.clear();
    }

    /** Only where nothing stands before the sky: on all else, and under the letters, they are still there. */
    static void lay(final Matrix4f view, final Matrix4f projection) {
        if (KEPT.isEmpty()) return;
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (final Plate p : KEPT) {
            final int dark = Math.min(255, (p.colour >>> 24) * DARKER) << 24 | p.colour & 0xFFFFFF;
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
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
