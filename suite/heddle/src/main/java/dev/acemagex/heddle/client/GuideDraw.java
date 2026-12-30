package dev.acemagex.heddle.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.client.OutlineWidth;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.slf4j.Logger;

/**
 * The inner guide in x-ray: the staff seen through the wood as one layer (0.13.0, the author's answer 90;
 * suite/heddle/docs/client-outlines.md), since 0.16.1 through its own wood only, at a quarter strength by default, with a
 * wireframe of its edges (B-192). The guide is one flat colour, so "one layer" needs only each pixel covered once,
 * and two ways give it, the player's {@code xray_layer}:
 * <ul>
 * <li>{@code target} (default): the world's depth copied into a picture of Heddle's own (a {@link TextureTarget} the
 * main target's size, with depth) before any body is drawn ({@link #capture}); at the guide's turn the guide drawn into
 * it, one layer at {@code xray_alpha} with its wireframe over it, depth tested against the copy (so walls hide it and
 * its own body does not), then that picture laid over the frame once at full alpha. Under Iris the bind and the restore
 * go through {@code RenderTarget.bindWrite}, the only call that moves Iris's "main target bound" flag, which gates its
 * shader swap (the analyst's check of the sketch, finding 1: a raw bind sends the guide into Iris's buffers, a raw
 * restore leaves the rest of the frame unshaded). Any failure, or a framebuffer bound here that is neither the main nor
 * the translucent target, draws {@code cull} instead.</li>
 * <li>{@code cull}: the guide's faces that face the camera, translucent, no depth test: one layer where the staff is
 * convex along the view, two where one part stands before another.</li>
 * </ul>
 * In {@code tint} mode ({@code guide_mode}) nothing is drawn here: the body's own faces carry it. Client thread only.
 * Internal.
 */
final class GuideDraw {

    private static final Logger LOG = LogUtils.getLogger();
    /** {@code GL_DRAW_FRAMEBUFFER_BINDING} (OpenGL 3.0), read through the game's own GL wrapper. */
    static final int GL_DRAW_FRAMEBUFFER_BINDING = 0x8CA6;

    /** The fallback: front faces only, translucent, no depth test, colour only. */
    private static final RenderType CULL = RenderType.create("heddle_guide_cull", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 16,
            false, true, RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setCullState(RenderStateShard.CULL)
                    .setDepthTestState(SeenThrough.STATE)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false));

    private TextureTarget target;
    private boolean targetFailed;
    private boolean failed;
    private boolean unknownLogged;
    private boolean unknownLoggedCapture;
    private MultiBufferSource.BufferSource own;
    /** 0.16.1: the world's depth was copied into the picture this frame, before the bodies (cleared after each draw). */
    private boolean fresh;
    /** 0.16.1: the picture was made or resized since the copy, which drops it. */
    private boolean resizedSince;
    private boolean captureFailed;

    /** The pull toward the camera (as the game's own lines are drawn), so the guide's lines never sink into a block it stands on. */
    static final float VIEW_PULL = 0.99975F;
    /** The wireframe's alpha: 0.8 (204/255), over the fill's {@code xray_alpha}. */
    static final int WIRE_ALPHA = 204;

    /** One body's guide to draw: its pose (cell units to camera-relative space), its skin's faces, its colour and its wireframe's edges (0.16.1). */
    record Piece(PoseStack.Pose pose, int[] faces, int rgb, List<FaceEdges.Edge> wire) { }

    /**
     * 0.16.1 (B-192): at {@code AFTER_BLOCK_ENTITIES}, before any body is drawn ({@link SceneDraw} calls it first), the
     * world's depth copied into the picture, so the guide drawn later is hidden by walls, terrain, entities and block
     * entities but not by its own body, which is not yet in the copy. Only when the guide would be drawn through the
     * target this frame. A failure stops the capture for the session; the guide is then drawn as before (no depth test).
     */
    void capture(final SceneService scenes, final ClientFrames frames) {
        if (!anyGuide(scenes, frames)) return;   // none in the level being drawn: the copy may be another level's, still to be used
        fresh = false;
        if (failed || targetFailed || captureFailed || !ClientConfig.guideXray() || !ClientConfig.xrayTarget()) return;
        final Minecraft mc = Minecraft.getInstance();
        try {
            fresh = TargetProtocol.capture(new CaptureCalls(mc));
            if (fresh) resizedSince = false;
        } catch (final RuntimeException e) {
            captureFailed = true;
            fresh = false;
            LOG.error("Heddle: copying the world's depth for the x-ray guide failed; the guide is drawn through walls from now on", e);
        }
    }

    private static boolean anyGuide(final SceneService scenes, final ClientFrames frames) {
        for (final SceneService.Shown s : scenes.live()) {
            if (!frames.inLevel(s.scene.target())) continue;
            for (final BodyState b : s.bodies.values()) if (b.live && !b.failed && b.body.guide().isPresent()) return true;
        }
        return false;
    }

    /** The picture made or resized to the main target's size, with depth, its stencil as the main target's; true when it changed. */
    private boolean ensureTarget(final RenderTarget main) {
        boolean changed = false;
        if (target == null) {
            target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
            changed = true;
        } else if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height, Minecraft.ON_OSX);
            changed = true;
        }
        // a blit of depth needs both formats alike: mirror the main target's stencil (a mod may turn it on later; one-way)
        if (main.isStencilEnabled() && !target.isStencilEnabled()) {
            target.enableStencil();
            changed = true;
        }
        return changed;
    }

    /** The capture's steps, as the game makes them. */
    private final class CaptureCalls implements TargetProtocol.CaptureCalls {
        private final Minecraft mc;

        CaptureCalls(final Minecraft mc) {
            this.mc = mc;
        }

        @Override
        public Object boundTarget() {
            return bound(mc, true);
        }

        @Override
        public void prepareTarget() {
            ensureTarget(mc.getMainRenderTarget());
        }

        @Override
        public void clearDepth() {
            RenderSystem.depthMask(true);
            target.setClearColor(0, 0, 0, 0);
            target.clear(Minecraft.ON_OSX);
        }

        @Override
        public void copyDepth() {
            target.copyDepthFrom(mc.getMainRenderTarget());
        }

        @Override
        public void restore(final Object t) {
            ((RenderTarget) t).bindWrite(true);
        }
    }

    void draw(final RenderLevelStageEvent event, final SceneService scenes, final ClientEntities entities) {
        if (failed || !ClientConfig.guideXray()) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || scenes.count() == 0) return;
        try {
            final List<Piece> pieces = gather(mc, event, scenes, entities);
            if (pieces.isEmpty()) return;
            final float alpha = ClientConfig.xrayAlpha();
            if (ClientConfig.xrayTarget() && !targetFailed && drawThroughTarget(mc, pieces, alpha)) return;
            drawCulled(pieces, alpha);
        } catch (final RuntimeException e) {
            failed = true;
            LOG.error("Heddle: drawing x-ray guides failed; none are drawn again this session", e);
        }
    }

    private static List<Piece> gather(final Minecraft mc, final RenderLevelStageEvent event, final SceneService scenes, final ClientEntities entities) {
        final List<Piece> out = new ArrayList<>();
        final float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        final ClientFrames frames = new ClientFrames(mc.level, entities, partial);
        final Vec3 cam = event.getCamera().getPosition();
        final double reach = mc.options.getEffectiveRenderDistance() * 16.0;
        for (final SceneService.Shown s : scenes.live()) {
            if (!frames.inLevel(s.scene.target())) continue;   // as SceneDraw and the picker skip it (a review of 715ea608, finding 4)
            for (final BodyState b : s.bodies.values()) {
                if (!b.live || b.failed || b.body.guide().isEmpty()) continue;
                final BodyDraw.Placed placed = BodyDraw.placed(frames, s.scene.target(), b, cam, reach);
                if (placed == null) continue;
                BodyDraw.remesh(b);
                if (b.mesh.guide().length == 0) continue;
                final PoseStack pose = new PoseStack();
                pose.last().pose().set(event.getPoseStack().last().pose());
                // 0.16.1: a hair toward the camera (positions are camera-relative), as the game's own lines are, so a line on
                // the guide's edge never sinks into a block the body stands on when depth tested against the copy
                pose.scale(VIEW_PULL, VIEW_PULL, VIEW_PULL);
                placed.apply(pose, cam, b.cells.grid().resolution());
                final List<FaceEdges.Edge> wire = ClientConfig.guideWireframe() ? b.wireframe.edges(b.mesh.guide()) : List.of();
                out.add(new Piece(pose.last(), b.mesh.guide(), b.body.look().guideArgb() & 0xFFFFFF, wire));
            }
        }
        return out;
    }

    /** Writes every piece's faces, each corner turned by its pose. */
    private static void write(final VertexConsumer out, final List<Piece> pieces, final int alphaByte) {
        for (final Piece p : pieces) {
            final int argb = alphaByte << 24 | p.rgb();
            for (final int face : p.faces()) for (final float[] c : CellMesher.corners(face)) out.addVertex(p.pose(), c[0], c[1], c[2]).setColor(argb);
        }
    }

    private void drawCulled(final List<Piece> pieces, final float alpha) {
        if (own == null) own = MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));
        write(own.getBuffer(CULL), pieces, TargetProtocol.alphaByte(alpha));
        own.endBatch();
    }

    /**
     * The seven steps of the target protocol, in the order {@link TargetProtocol#run} holds. Returns false (nothing
     * drawn, nothing left bound) when this frame cannot use the target, so the caller draws {@code cull}; a failure stops
     * the target for the session.
     */
    private boolean drawThroughTarget(final Minecraft mc, final List<Piece> pieces, final float alpha) {
        try {
            return TargetProtocol.run(new GameCalls(mc, pieces, alpha));
        } catch (final RuntimeException e) {
            targetFailed = true;
            LOG.error("Heddle: the x-ray guide's own picture failed; it is drawn with culling from now on", e);
            return false;
        }
    }

    /** The protocol's steps, as the game makes them. */
    private final class GameCalls implements TargetProtocol.Calls {
        private final Minecraft mc;
        private final List<Piece> pieces;
        private final float alpha;

        GameCalls(final Minecraft mc, final List<Piece> pieces, final float alpha) {
            this.mc = mc;
            this.pieces = pieces;
            this.alpha = alpha;
        }

        @Override
        public Object boundTarget() {
            return bound(mc, false);
        }

        @Override
        public void prepareTarget() {
            // 2. the picture, the main target's size, checked every frame (no event is fired on a resize); a change drops the copy
            if (ensureTarget(mc.getMainRenderTarget())) resizedSince = true;
        }

        @Override
        public void clearAndBind() {
            // 3. bound, and its colour alone cleared: its depth holds the copy taken before the bodies (0.16.1)
            target.bindWrite(false);
            RenderSystem.clearColor(0, 0, 0, 0);
            RenderSystem.clear(GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        }

        @Override
        public void drawGuide() {
            // 4. the guide one layer, no blend, its alpha the fill's own (0.16.1: xray_alpha), depth tested against the copy
            //    when there is a fresh one (walls hide it, its own body is not in the copy), else no depth test as before
            //    0.16.2: with near edges only, the fill also writes its depth, pushed back a hair, so its own near side hides
            //    its far edges (TargetProtocol.depthPlan)
            final boolean anyWire = pieces.stream().anyMatch(p -> !p.wire().isEmpty());
            final TargetProtocol.DepthPlan plan = TargetProtocol.depthPlan(TargetProtocol.depthTested(fresh, resizedSince),
                    ClientConfig.wireframeNearOnly(), anyWire);
            RenderSystem.disableBlend();
            if (plan.clearDepthFirst()) {
                RenderSystem.depthMask(true);
                RenderSystem.clearDepth(1.0);
                RenderSystem.clear(GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            }
            depthTest(plan.testFill());
            RenderSystem.depthMask(plan.writeFill());
            if (plan.offsetFill()) {
                RenderSystem.polygonOffset(1F, 1F);
                RenderSystem.enablePolygonOffset();
            }
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            final BufferBuilder guide = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            write(guide, pieces, TargetProtocol.alphaByte(alpha));
            final MeshData mesh = guide.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
            RenderSystem.disablePolygonOffset();
            RenderSystem.polygonOffset(0F, 0F);   // the values back too, as the game's own render states leave them (a review of 35a982a4, finding 2)
            RenderSystem.depthMask(false);
            // 0.16.1: the wireframe of the guide's own shape, a lighter shade, over the fill
            if (!anyWire) return;
            depthTest(plan.testLines());
            RenderSystem.setShader(GameRenderer::getRendertypeLinesShader);
            RenderSystem.lineWidth(OutlineWidth.MEDIUM.lineWidth());
            final BufferBuilder lines = Tesselator.getInstance().begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
            writeWire(lines, pieces);
            final MeshData wire = lines.build();
            if (wire != null) BufferUploader.drawWithShader(wire);
        }

        @Override
        public void restore(final Object t) {
            // 5. back to what was bound, through bindWrite (Iris's shader swap follows it)
            ((RenderTarget) t).bindWrite(true);
        }

        @Override
        public void composite() {
            // 6. the picture laid over the frame once; each pixel's alpha is the picture's own (the fill's, the lines')
            GuideDraw.this.composite(255);
        }

        @Override
        public void resetState() {
            // 7. the game's ordinary state again (0.16.1: the depth function and line width too); the copy is used up
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL_LEQUAL);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.lineWidth(1F);
            RenderSystem.disablePolygonOffset();
            RenderSystem.polygonOffset(0F, 0F);   // the values back too, as the game's own render states leave them (a review of 35a982a4, finding 2)
            fresh = false;
        }
    }

    /** The bound render target: the main one, or the translucent one (Fabulous graphics without Sodium); null for anything else. */
    private Object bound(final Minecraft mc, final boolean forCapture) {
        final int bound = GlStateManager._getInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        final RenderTarget main = mc.getMainRenderTarget();
        if (main.frameBufferId == bound) return main;
        final RenderTarget translucent = mc.levelRenderer.getTranslucentTarget();
        if (translucent != null && translucent.frameBufferId == bound) return translucent;
        // each caller its own warning, once each (a review of 06f1ae2d, finding 4): the capture's only skips the depth copy
        if (forCapture && !unknownLoggedCapture) {
            unknownLoggedCapture = true;
            LOG.warn("Heddle: the framebuffer bound before the bodies are drawn ({}) is neither the game's main target nor its translucent one; "
                    + "the world's depth is not copied while that lasts, so the x-ray guide shows through walls", bound);
        } else if (!forCapture && !unknownLogged) {
            unknownLogged = true;
            LOG.warn("Heddle: the framebuffer bound when the x-ray guide is drawn ({}) is neither the game's main target nor its translucent one; "
                    + "the guide is drawn with culling while that lasts (xray_layer target cannot be used)", bound);
        }
        return null;
    }

    /** Writes every piece's wireframe as lines, each edge's normal along it (the lines shader's need). */
    private static void writeWire(final VertexConsumer out, final List<Piece> pieces) {
        for (final Piece p : pieces) {
            final int argb = WIRE_ALPHA << 24 | GuideWireframe.lineRgb(p.rgb());
            for (final FaceEdges.Edge e : p.wire()) {
                final float nx = e.axis() == 0 ? 1F : 0F;
                final float ny = e.axis() == 1 ? 1F : 0F;
                final float nz = e.axis() == 2 ? 1F : 0F;
                out.addVertex(p.pose(), e.x() + e.lx(), e.y() + e.ly(), e.z() + e.lz()).setColor(argb).setNormal(p.pose(), nx, ny, nz);
                out.addVertex(p.pose(), e.x1() + e.lx(), e.y1() + e.ly(), e.z1() + e.lz()).setColor(argb).setNormal(p.pose(), nx, ny, nz);
            }
        }
    }

    /** {@code GL_COLOR_BUFFER_BIT} and {@code GL_LEQUAL}, named without LWJGL (suite rule: the game's wrappers only). */
    static final int GL_COLOR_BUFFER_BIT = 0x4000;
    static final int GL_LEQUAL = 0x0203;
    /** {@code GL_DEPTH_BUFFER_BIT} (0.16.2). */
    static final int GL_DEPTH_BUFFER_BIT = 0x0100;

    /** Depth testing on with LEQUAL, or off. */
    private static void depthTest(final boolean on) {
        if (on) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL_LEQUAL);
        } else {
            RenderSystem.disableDepthTest();
        }
    }

    private void composite(final int alphaByte) {
        layOver(target.getColorTextureId(), alphaByte);
    }

    /** A picture laid over the frame once with the translucent blend (0.17.0: shared with the face outline's near pass). */
    static void layOver(final int colorTextureId, final int alphaByte) {
        final Matrix4fStack modelView = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        modelView.pushMatrix();
        try {
            modelView.identity();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
            RenderSystem.enableBlend();
            // the translucent blend, which keeps the destination's alpha (a review of 715ea608, finding 3)
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.setShaderTexture(0, colorTextureId);
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            final BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            // 0.16.1: full, the picture's own alpha carries the fill's xray_alpha (a rounded byte, 0.1 is 26/255 and passes
            // the shaders' 0.1 test) and the lines' 0.8
            final int a = alphaByte;
            quad.addVertex(-1, -1, 0).setUv(0, 0).setColor(255, 255, 255, a);
            quad.addVertex(1, -1, 0).setUv(1, 0).setColor(255, 255, 255, a);
            quad.addVertex(1, 1, 0).setUv(1, 1).setColor(255, 255, 255, a);
            quad.addVertex(-1, 1, 0).setUv(0, 1).setColor(255, 255, 255, a);
            BufferUploader.drawWithShader(quad.buildOrThrow());
        } finally {
            modelView.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
        }
    }

    /** The level went: the picture's memory too. */
    void close() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
    }
}
