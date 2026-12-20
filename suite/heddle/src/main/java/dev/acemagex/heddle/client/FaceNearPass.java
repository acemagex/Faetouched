package dev.acemagex.heddle.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.BlockFace;
import dev.acemagex.heddle.api.client.FaceOutline;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * The face outlines seen through blocks that draw only their frontmost edges (0.17.0, B-196: {@link FaceOutline.Edges#NEAR},
 * the author: "It should only be for frontmost faces I think"). Each set is seen as one solid thing standing alone: in a
 * picture of Heddle's own with a depth buffer of its own (so rock in front never hides it), the set's faces are drawn to
 * depth only, pushed back a hair, then its lines depth tested against them, so an edge behind a nearer face of the set
 * is not drawn; the picture is laid over the frame once. The same protocol as the x-ray guide's target
 * ({@link TargetProtocol}): binds and restores through {@code bindWrite}, which Iris follows. A frame that cannot use
 * the picture (an unknown framebuffer bound), or a failure, draws the outline's {@link FaceOutline.Edges#FACING} edges
 * instead (for the session, after a failure).
 *
 * <p>0.18.2 (B-207, the author: "The outline should not draw in front of spikes/the web"): every face outline is drawn
 * in the picture, whatever its edges and depth ({@link Hide}), and before the picture is laid over the frame the props,
 * drawings and bodies seen this frame are cut out of it ({@link CutShapes}), so none of them ever has a line over it.
 * Seen means in front of the world: {@link #captureWorld} copies the world's depth before any of them is drawn, and the
 * cutting is depth tested against that copy, so a spike behind rock cuts nothing and the lines still show through the
 * rock. With no copy this frame nothing is cut. Client thread only. Internal.
 */
final class FaceNearPass {

    private static final Logger LOG = LogUtils.getLogger();

    /** What hides an outline's lines in the picture: nothing, its own nearer faces, or the world. */
    enum Hide { NOTHING, OWN_FACES, WORLD }

    /** One outline to draw: its faces, the edges to write, its colour and line width, and what hides its lines. */
    record Piece(List<BlockFace> faces, List<FaceEdges.Edge> edges, int argb, float lineWidth, Hide hide) { }

    private TextureTarget target;
    /** 0.18.2: the world's depth before any prop, drawing or body was drawn. */
    private TextureTarget world;
    /** 0.18.2: that copy was made this frame (used up by each draw). */
    private boolean worldFresh;
    private boolean captureFailed;
    private boolean unknownLoggedCapture;
    private boolean failed;
    private boolean unknownLogged;

    boolean failed() {
        return failed;
    }

    /** Copies the world's depth; called before the frame's first prop. A failure stops the copying: nothing is cut then. */
    void captureWorld() {
        worldFresh = false;
        if (failed || captureFailed) return;
        final Minecraft mc = Minecraft.getInstance();
        try {
            worldFresh = TargetProtocol.capture(new WorldCalls(mc));
        } catch (final RuntimeException e) {
            captureFailed = true;
            LOG.error("Heddle: copying the world's depth for the face outlines failed; their lines are drawn over props and drawings from now on", e);
        }
    }

    /** The copy is this frame's alone: the next draw without a new one cuts nothing. */
    void dropWorld() {
        worldFresh = false;
    }

    /** Whether the world's depth was copied this frame, so the scenes' shapes can be cut out. */
    boolean cuts() {
        return worldFresh && !failed;
    }

    /** Draws the pieces, {@code over} cut out of them (or null); false when it could not (the caller then draws their edges directly). */
    boolean draw(final PoseStack.Pose last, final Vec3 cam, final List<Piece> pieces, final CutShapes over) {
        if (failed || pieces.isEmpty()) return !failed;
        final Minecraft mc = Minecraft.getInstance();
        try {
            return TargetProtocol.run(new Calls(mc, last, cam, pieces, over));
        } catch (final RuntimeException e) {
            failed = true;
            LOG.error("Heddle: drawing face outlines' frontmost edges failed; their lines are drawn directly from now on, over props and drawings", e);
            return false;
        }
    }

    /** The level went: the picture's memory too. */
    void close() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
        if (world != null) {
            world.destroyBuffers();
            world = null;
        }
        worldFresh = false;
    }

    /** The main render target or the translucent one, whichever is bound; null for anything else. */
    private static RenderTarget known(final Minecraft mc, final int bound) {
        final RenderTarget main = mc.getMainRenderTarget();
        if (main.frameBufferId == bound) return main;
        final RenderTarget translucent = mc.levelRenderer.getTranslucentTarget();
        return translucent != null && translucent.frameBufferId == bound ? translucent : null;
    }

    /** A picture the main target's size, with depth, its stencil as the main target's (a blit of depth needs both alike). */
    private static TextureTarget sized(final TextureTarget now, final RenderTarget main) {
        TextureTarget t = now;
        if (t == null) {
            t = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (t.width != main.width || t.height != main.height) {
            t.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        if (main.isStencilEnabled() && !t.isStencilEnabled()) t.enableStencil();
        return t;
    }

    /** The world's depth copied, in the order {@link TargetProtocol#capture} holds. */
    private final class WorldCalls implements TargetProtocol.CaptureCalls {
        private final Minecraft mc;

        WorldCalls(final Minecraft mc) {
            this.mc = mc;
        }

        @Override
        public Object boundTarget() {
            final int id = GlStateManager._getInteger(GuideDraw.GL_DRAW_FRAMEBUFFER_BINDING);
            final RenderTarget t = known(mc, id);
            if (t == null && !unknownLoggedCapture) {
                unknownLoggedCapture = true;
                LOG.warn("Heddle: the framebuffer bound before props are drawn ({}) is neither the game's main target nor its translucent one; "
                        + "the world's depth is not copied while that lasts, so face outlines are drawn over props and drawings", id);
            }
            return t;
        }

        @Override
        public void prepareTarget() {
            world = sized(world, mc.getMainRenderTarget());
        }

        @Override
        public void clearDepth() {
            RenderSystem.depthMask(true);
            world.setClearColor(0, 0, 0, 0);
            world.clear(Minecraft.ON_OSX);
        }

        @Override
        public void copyDepth() {
            world.copyDepthFrom(mc.getMainRenderTarget());
        }

        @Override
        public void restore(final Object t) {
            ((RenderTarget) t).bindWrite(true);
        }
    }

    private final class Calls implements TargetProtocol.Calls {
        private final Minecraft mc;
        private final PoseStack.Pose last;
        private final Vec3 cam;
        private final List<Piece> pieces;
        private final CutShapes over;
        /** The target bound at the start, whose depth a {@link Hide#WORLD} piece is tested against. */
        private RenderTarget bound;
        private List<CutShapes.Batch> cut = List.of();

        Calls(final Minecraft mc, final PoseStack.Pose last, final Vec3 cam, final List<Piece> pieces, final CutShapes over) {
            this.mc = mc;
            this.last = last;
            this.cam = cam;
            this.pieces = pieces;
            this.over = over;
        }

        @Override
        public Object boundTarget() {
            final int id = GlStateManager._getInteger(GuideDraw.GL_DRAW_FRAMEBUFFER_BINDING);
            bound = known(mc, id);
            if (bound != null) return bound;
            if (!unknownLogged) {
                unknownLogged = true;
                LOG.warn("Heddle: the framebuffer bound when face outlines are drawn ({}) is neither the game's main target nor its translucent one; "
                        + "their lines are drawn directly while that lasts, over props and drawings, and not only the frontmost", id);
            }
            return null;
        }

        @Override
        public void prepareTarget() {
            target = sized(target, mc.getMainRenderTarget());
            // each shape's texture, read here: it moves the bound framebuffer, which the next step sets
            if (over != null) cut = over.batches();
        }

        @Override
        public void clearAndBind() {
            target.bindWrite(false);
            RenderSystem.clearColor(0, 0, 0, 0);
            RenderSystem.clear(GuideDraw.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        }

        @Override
        public void drawGuide() {
            final Matrix4f m = last.pose();
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GuideDraw.GL_LEQUAL);
            for (final Piece p : pieces) {
                switch (p.hide()) {
                    case WORLD -> {
                        // 0.18.2: the frame's own depth, as it is now
                        target.copyDepthFrom(bound);
                        target.bindWrite(false);
                    }
                    case NOTHING, OWN_FACES -> {
                        // each set alone: its own depth only, cleared for it
                        RenderSystem.depthMask(true);
                        RenderSystem.clearDepth(1.0);
                        RenderSystem.clear(GuideDraw.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
                    }
                }
                if (p.hide() == Hide.OWN_FACES) {
                    // its faces to depth only, pushed back a hair, so its lines on its near faces pass and those behind fail
                    RenderSystem.colorMask(false, false, false, false);
                    RenderSystem.polygonOffset(1F, 1F);
                    RenderSystem.enablePolygonOffset();
                    RenderSystem.setShader(GameRenderer::getPositionColorShader);
                    final BufferBuilder quads = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                    for (final BlockFace f : p.faces()) {
                        for (final float[] c : corners(f, cam)) quads.addVertex(m, c[0], c[1], c[2]).setColor(0xFFFFFFFF);
                    }
                    final MeshData faces = quads.build();
                    if (faces != null) BufferUploader.drawWithShader(faces);
                    RenderSystem.disablePolygonOffset();
                    RenderSystem.polygonOffset(0F, 0F);
                    RenderSystem.colorMask(true, true, true, true);
                }
                RenderSystem.depthMask(false);
                // its lines, depth tested against what hides them
                RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
                RenderSystem.lineWidth(p.lineWidth());
                final BufferBuilder lines = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
                for (final FaceEdges.Edge e : p.edges()) {
                    final float nx = e.axis() == 0 ? 1F : 0F;
                    final float ny = e.axis() == 1 ? 1F : 0F;
                    final float nz = e.axis() == 2 ? 1F : 0F;
                    lines.addVertex(m, (float) (e.x() - cam.x) + e.lx(), (float) (e.y() - cam.y) + e.ly(), (float) (e.z() - cam.z) + e.lz())
                            .setColor(p.argb()).setNormal(last, nx, ny, nz);
                    lines.addVertex(m, (float) (e.x1() - cam.x) + e.lx(), (float) (e.y1() - cam.y) + e.ly(), (float) (e.z1() - cam.z) + e.lz())
                            .setColor(p.argb()).setNormal(last, nx, ny, nz);
                }
                final MeshData wire = lines.build();
                if (wire != null) BufferUploader.drawWithShader(wire);
            }
            if (!cut.isEmpty()) cutOut();
        }

        /**
         * 0.18.2: the props, drawings and bodies seen this frame taken out of the picture: drawn over it where they are in
         * front of the world's depth, the blend keeping the picture's colour and multiplying its alpha by what each shape
         * leaves uncovered.
         */
        private void cutOut() {
            target.copyDepthFrom(world);
            target.bindWrite(false);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GuideDraw.GL_LEQUAL);
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            CutShapes.draw(cut);
        }

        @Override
        public void restore(final Object t) {
            ((RenderTarget) t).bindWrite(true);
        }

        @Override
        public void composite() {
            GuideDraw.layOver(target.getColorTextureId(), 255);
        }

        @Override
        public void resetState() {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GuideDraw.GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.disablePolygonOffset();
            RenderSystem.polygonOffset(0F, 0F);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.lineWidth(1F);
        }
    }

    /** A face's square, its four corners relative to the camera. */
    static float[][] corners(final BlockFace f, final Vec3 cam) {
        final BlockPos p = f.pos();
        final Direction d = f.face();
        final int n = d.getAxis().ordinal();
        final double[] at = {p.getX(), p.getY(), p.getZ()};
        if (d.getAxisDirection() == Direction.AxisDirection.POSITIVE) at[n] += 1;
        final int a = (n + 1) % 3;
        final int b = (n + 2) % 3;
        final double[][] out = new double[4][];
        final int[][] steps = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < 4; i++) {
            final double[] c = at.clone();
            c[a] += steps[i][0];
            c[b] += steps[i][1];
            out[i] = c;
        }
        final float[][] rel = new float[4][];
        for (int i = 0; i < 4; i++) rel[i] = new float[] {(float) (out[i][0] - cam.x), (float) (out[i][1] - cam.y), (float) (out[i][2] - cam.z)};
        return rel;
    }
}
