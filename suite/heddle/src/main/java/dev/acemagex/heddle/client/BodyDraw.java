package dev.acemagex.heddle.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.TargetIdentity;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * Drawing bodies of cells (0.13.0, suite/heddle/docs/scenes-cell-bodies.md), solid, at {@code AFTER_BLOCK_ENTITIES} with the
 * scenes. Two ways, the player's {@code body_draw}:
 * <ul>
 * <li>{@code buffer}: each body's surface is a {@link VertexBuffer} in the block format, built through a
 * {@link BufferBuilder} (so under Iris it is built in the pack's extended format while a pack is in use), its light and
 * face shade baked in, laid out as a terrain section (vertices relative to the anchor in world axes, the shader's
 * {@code ChunkOffset} the anchor's place less the camera, set back to 0 after the draw) so the game's fog falls on it,
 * drawn with the game's solid shader; rebuilt when the drawn cells, the light in front of its faces (read every 4 ticks),
 * the guide mode or the vertex format (a probe built the same way about once a second: a shader pack switched on or off)
 * change.</li>
 * <li>{@code immediate}: the second trial's way, every face written each frame through
 * {@code Sheets.solidBlockSheet()} on the scenes' buffer source, from the cached mesh.</li>
 * </ul>
 * A body riding an entity turns every frame, so it is drawn the immediate way in either setting.
 * One body's failure stops that body for the session (logged once), not its scene ID. Client thread only. Internal.
 */
final class BodyDraw {

    private static final Logger LOG = LogUtils.getLogger();
    /** How often the light in front of a body's faces is read again, in game ticks. */
    private static final long LIGHT_TICKS = 4;
    /** How often the vertex format is probed, in nanoseconds. */
    private static final long PROBE_NANOS = 1_000_000_000L;

    private ByteBufferBuilder bytes;
    private VertexFormat probed;
    private long lastProbe;
    private int formatGeneration;

    /** Every body's buffer is rebuilt at its next frame (a resource reload moved the atlas). */
    void invalidate() {
        formatGeneration++;
    }

    /** Draws every body of one scene. */
    void draw(final Minecraft mc, final PoseStack pose, final Matrix4f modelView, final Matrix4f projection, final MultiBufferSource base,
              final ClientFrames frames, final SceneService.Shown s, final Vec3 cam, final double reach) {
        if (s.bodies.isEmpty()) return;
        probeFormat();
        final boolean buffered = ClientConfig.bodyBuffered();
        final boolean tint = !ClientConfig.guideXray();
        final long now = System.nanoTime();
        for (final BodyState b : s.bodies.values()) {
            if (!b.live || b.failed) continue;
            try {
                b.cells.expire(now);
                final Placed placed = placed(frames, s.scene.target(), b, cam, reach);
                if (placed == null) continue;
                remesh(b);
                pose.pushPose();
                try {
                    placed.apply(pose, cam, b.cells.grid().resolution());
                    final Faces faces = new Faces(frames, s.scene.target(), b, placed.posed, placed.at);
                    // a riding body turns every frame: its buffer would be rebuilt every frame, so it is drawn the immediate way
                    if (buffered && !(b.body.at() instanceof dev.acemagex.heddle.api.Anchor.EntityPoint)) {
                        drawBuffered(mc, placed, cam, modelView, projection, b, faces, tint);
                    } else {
                        drawImmediate(mc, pose, base, b, faces, tint);
                    }
                } finally {
                    pose.popPose();
                }
            } catch (final RuntimeException e) {
                b.failed = true;
                b.close();
                s.failBody(b.body.key());
                // a build that threw leaves its vertices in the shared bytes, which the next upload would start with
                if (bytes != null) {
                    bytes.close();
                    bytes = null;
                }
                LOG.error("Heddle: drawing body {} of scene {} failed; that body is not drawn again this session", b.body.key(), s.id, e);
            }
        }
    }

    /** Where a body is this frame: its anchor's frame posed, and its pose worked out. */
    record Placed(AnchorFrame.Frame posed, PropPose.Between at) {
        /** Turns the pose stack from camera-relative world space into the body's cell units. */
        void apply(final PoseStack pose, final Vec3 cam, final int resolution) {
            final Vec3 o = posed.origin().subtract(cam);
            pose.translate(o.x, o.y, o.z);
            pose.mulPose(posed.rotation());
            pose.scale(at.scale(), at.scale(), at.scale());
            pose.translate(-at.pivot().x, -at.pivot().y, -at.pivot().z);
            pose.scale(1F / resolution, 1F / resolution, 1F / resolution);
        }
    }

    /** A body's place this frame, or null when its anchor has no frame here or it is farther than {@code reach}. */
    static Placed placed(final ClientFrames frames, final TargetIdentity target, final BodyState b, final Vec3 cam, final double reach) {
        final Optional<AnchorFrame.Frame> anchor = frames.frame(target, b.body.at());
        if (anchor.isEmpty() || anchor.get().origin().distanceToSqr(cam) > reach * reach) return null;
        final PropPose.Between at = PropPose.Between.of(b.body.pose());
        return new Placed(AnchorFrames.posed(anchor.get(), at.offset(), at.rotation()), at);
    }

    /** Meshes the body again if its drawn cells changed since its last mesh. */
    static void remesh(final BodyState b) {
        if (b.mesh == null || b.meshStamp != b.cells.stamp()) {
            b.mesh = CellMesher.mesh(b.cells);
            b.meshStamp = b.cells.stamp();
        }
    }

    // ---------------------------------------------------------------- buffer

    /**
     * The buffer path, drawn as vanilla draws a terrain section, so its fog is right: the vertices are kept relative to
     * the body's anchor in world axes (the turn, scale, pivot and cell size baked in), the shader's {@code ChunkOffset} is
     * the anchor's origin less the camera, and the model-view is the frame's own. The solid shader measures fog from
     * {@code Position + ChunkOffset}, before the model-view, so it must be the camera-relative place (a review of
     * 6c5b7912, finding 1).
     */
    private void drawBuffered(final Minecraft mc, final Placed placed, final Vec3 cam, final Matrix4f modelView, final Matrix4f projection,
                              final BodyState b, final Faces faces, final boolean tint) {
        final ClientLevel level = faces.frames.level();
        if (b.lastLightTick == Long.MIN_VALUE || level.getGameTime() - b.lastLightTick >= LIGHT_TICKS || level.getGameTime() < b.lastLightTick) {
            b.lastLightTick = level.getGameTime();
            b.lightKey = faces.lightKey();
        }
        final long key = b.lightKey * 31 + faces.turnKey() * 7 + (tint ? 1 : 0) + 131L * formatGeneration;
        if (b.buffer == null || b.bufferStamp != b.meshStamp || b.bufferLightKey != key || !java.util.Objects.equals(b.bufferFormat, probed)) {
            upload(mc, b, placed, faces, tint);
            b.bufferStamp = b.meshStamp;
            b.bufferLightKey = key;
        }
        if (b.buffer == null) return;   // no face to draw
        final RenderType type = RenderType.solid();
        type.setupRenderState();
        ShaderInstance shader = null;
        try {
            shader = RenderSystem.getShader();
            if (shader == null) return;
            final Vec3 o = placed.posed.origin().subtract(cam);
            if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set((float) o.x, (float) o.y, (float) o.z);
            b.buffer.bind();
            b.buffer.drawWithShader(modelView, projection, shader);
        } finally {
            // back to 0, as vanilla's renderSectionLayer leaves it: Sodium replaces that method and never resets it, so a
            // leftover offset would shift every later solid draw (falling blocks, moved blocks; a review of 5ba5d9db)
            // set only, as vanilla does: the uniform is marked dirty and the shader's next apply() uploads it
            if (shader != null && shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0F, 0F, 0F);
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }

    private void upload(final Minecraft mc, final BodyState b, final Placed placed, final Faces faces, final boolean tint) {
        if (b.mesh.surface().length == 0) {
            if (b.buffer != null) {
                b.buffer.close();
                b.buffer = null;
            }
            return;
        }
        if (bytes == null) bytes = new ByteBufferBuilder(1 << 16);
        final BufferBuilder out = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        final Sprites sprites = Sprites.of(mc, b.body);
        final int res = b.cells.grid().resolution();
        // cell units to the anchor's origin in world axes: the turn, scale, pivot and cell size, not the origin (ChunkOffset carries it)
        final PoseStack local = new PoseStack();
        local.mulPose(placed.posed.rotation());
        local.scale(placed.at.scale(), placed.at.scale(), placed.at.scale());
        local.translate(-placed.at.pivot().x, -placed.at.pivot().y, -placed.at.pivot().z);
        local.scale(1F / res, 1F / res, 1F / res);
        for (final int face : b.mesh.surface()) {
            final int rgb = BodyPaint.colour(face, b.body.look().guideArgb(), tint);
            final float shade = faces.shade(face);
            final int light = faces.light(face);
            writeFace(out, local.last(), face, sprites, res, BodyPaint.scale(rgb, shade), light, false);
        }
        final MeshData mesh = out.buildOrThrow();
        b.bufferFormat = mesh.drawState().format();
        if (b.buffer == null) b.buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        b.buffer.bind();
        b.buffer.upload(mesh);   // closes the mesh
        VertexBuffer.unbind();
    }

    /**
     * About once a second, builds one quad in the block format the way a body's buffer is built and keeps the format it
     * came back in: when Iris starts or stops extending it (a shader pack switched on or off), every buffer is rebuilt
     * (suite/heddle/docs/scenes-cell-bodies.md; the analyst's check, finding 3).
     */
    private void probeFormat() {
        final long now = System.nanoTime();
        if (probed != null && now - lastProbe < PROBE_NANOS) return;
        lastProbe = now;
        if (bytes == null) bytes = new ByteBufferBuilder(1 << 16);
        final BufferBuilder probe = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        for (int i = 0; i < 4; i++) probe.addVertex(0, 0, 0).setColor(-1).setUv(0, 0).setLight(0).setNormal(0, 1, 0);
        try (MeshData m = probe.buildOrThrow()) {
            final VertexFormat f = m.drawState().format();
            if (probed != null && !probed.equals(f)) formatGeneration++;
            probed = f;
        }
    }

    // ---------------------------------------------------------------- immediate

    private void drawImmediate(final Minecraft mc, final PoseStack pose, final MultiBufferSource base, final BodyState b, final Faces faces, final boolean tint) {
        final VertexConsumer out = base.getBuffer(Sheets.solidBlockSheet());
        final Sprites sprites = Sprites.of(mc, b.body);
        final int res = b.cells.grid().resolution();
        for (final int face : b.mesh.surface()) writeFace(out, pose.last(), face, sprites, res, BodyPaint.colour(face, b.body.look().guideArgb(), tint), faces.light(face), true);
    }

    // ---------------------------------------------------------------- faces

    /**
     * One cell face, textured with the wood at the pixel its cell stands for: the end sprite on top and bottom, the side
     * sprite elsewhere, its grain running along y (the trial's mapping). The pose turns the cell-unit corners: into
     * camera-relative space (immediate), or into the anchor-relative world axes the buffer is laid out in.
     */
    static void writeFace(final VertexConsumer out, final PoseStack.Pose pose, final int face, final Sprites sprites, final int res, final int argb,
                          final int light, final boolean overlay) {
        final int[] n = CellMesher.DIRS[CellMesher.dir(face)];
        final float[][] corners = CellMesher.corners(face);
        final boolean top = n[1] != 0;
        final TextureAtlasSprite sprite = top ? sprites.end : sprites.side;
        final int cx = CellMesher.x(face);
        final int cy = CellMesher.y(face);
        final int cz = CellMesher.z(face);
        for (final float[] p : corners) {
            final float[] uv = BodyPaint.uv(p, n, cx, cy, cz, res, top);
            final float u = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * uv[0];
            final float v = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * uv[1];
            final VertexConsumer vtx = out.addVertex(pose, p[0], p[1], p[2]);
            vtx.setColor(argb).setUv(u, v);
            if (overlay) vtx.setOverlay(OverlayTexture.NO_OVERLAY);
            vtx.setLight(light);
            vtx.setNormal(pose, n[0], n[1], n[2]);
        }
    }

    /** The two sprites of a body's look, from the block atlas. */
    record Sprites(TextureAtlasSprite side, TextureAtlasSprite end) {
        static Sprites of(final Minecraft mc, final Drawing.Body body) {
            final Function<ResourceLocation, TextureAtlasSprite> atlas = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            return new Sprites(atlas.apply(body.look().side()), atlas.apply(body.look().end()));
        }
    }

    /** What a body's faces see this frame: the light in front of each, and its direction in the world for shade. */
    private static final class Faces {
        final ClientFrames frames;
        private final TargetIdentity target;
        private final BodyState body;
        private final AnchorFrame.Frame posed;
        private final PropPose.Between at;
        private final Direction[] world = new Direction[6];
        private final int riding;

        Faces(final ClientFrames frames, final TargetIdentity target, final BodyState body, final AnchorFrame.Frame posed, final PropPose.Between at) {
            this.frames = frames;
            this.target = target;
            this.body = body;
            this.posed = posed;
            this.at = at;
            for (int d = 0; d < 6; d++) {
                final int[] o = CellMesher.DIRS[d];
                final Vec3 w = AnchorFrames.directionToWorld(posed, new Vec3(o[0], o[1], o[2]));
                world[d] = Direction.getNearest(w.x, w.y, w.z);
            }
            riding = body.body.at() instanceof dev.acemagex.heddle.api.Anchor.EntityPoint ? riderLight() : -1;
        }

        private int riderLight() {
            final dev.acemagex.heddle.api.Anchor.EntityPoint e = (dev.acemagex.heddle.api.Anchor.EntityPoint) body.body.at();
            final net.minecraft.world.entity.Entity entity = frames.entity(e.uuid());
            return entity == null ? LevelRenderer.getLightColor(frames.level(), BlockPos.containing(posed.origin()))
                    : Minecraft.getInstance().getEntityRenderDispatcher().getPackedLightCoords(entity, frames.partial());
        }

        /** A face's shade, by its direction in the world (vanilla's: up 1, down 0.5, the sides 0.8 and 0.6; the Nether's own). */
        float shade(final int face) {
            return frames.level().getShade(world[CellMesher.dir(face)], true);
        }

        /** Which way each of the body's six faces points in the world, as one number (a riding body turning changes it). */
        long turnKey() {
            long k = 0;
            for (final Direction d : world) k = k * 6 + d.get3DDataValue();
            return k;
        }

        /** The light at each block in front of a face, read once per block this frame (many faces share a block). */
        private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap lights = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();

        /** A face's light: riding, the entity's; at a block, the light of the block in front of the face. */
        int light(final int face) {
            if (riding >= 0) return riding;
            final long pos = BlockPos.asLong(Mth.floor(frontX(face)), Mth.floor(frontY), Mth.floor(frontZ));
            final int known = lights.getOrDefault(pos, Integer.MIN_VALUE);
            if (known != Integer.MIN_VALUE) return known;
            final int l = LevelRenderer.getLightColor(frames.level(), BlockPos.of(pos));
            lights.put(pos, l);
            return l;
        }

        /**
         * A number from the light of every block in front of a face, to tell whether any changed since the buffer was
         * baked. The blocks are worked out once per mesh and place ({@link BodyState#lightBlocks}), so this reads a
         * handful of lights, not one a face.
         */
        long lightKey() {
            if (riding >= 0) return riding;
            if (body.lightBlocks == null || body.lightBlocksStamp != body.meshStamp || !posed.origin().equals(body.lightBlocksOrigin)) {
                final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet set = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
                for (final int face : body.mesh.surface()) set.add(BlockPos.asLong(Mth.floor(frontX(face)), Mth.floor(frontY), Mth.floor(frontZ)));
                body.lightBlocks = set.toLongArray();
                body.lightBlocksStamp = body.meshStamp;
                body.lightBlocksOrigin = posed.origin();
            }
            long k = 0;
            for (final long pos : body.lightBlocks) k = k * 31 + LevelRenderer.getLightColor(frames.level(), BlockPos.of(pos));
            return k;
        }

        private double frontY;
        private double frontZ;

        /** The point just in front of a face's centre, in the world; returns x and leaves y and z in fields (no allocation per face). */
        private double frontX(final int face) {
            final Vec3 w = front(face);
            frontY = w.y;
            frontZ = w.z;
            return w.x;
        }

        /** The point just in front of a face's centre, in the world. */
        private Vec3 front(final int face) {
            final int res = body.cells.grid().resolution();
            final int[] n = CellMesher.DIRS[CellMesher.dir(face)];
            final Vec3 local = new Vec3((CellMesher.x(face) + 0.5 + n[0] * 0.75) / res, (CellMesher.y(face) + 0.5 + n[1] * 0.75) / res,
                    (CellMesher.z(face) + 0.5 + n[2] * 0.75) / res);
            return AnchorFrames.modelToWorld(posed, at.scale(), at.pivot(), local);
        }
    }
}
