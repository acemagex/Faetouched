package dev.acemagex.heddle.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropPose;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * Draws weaves, small models in rows (0.35.0, suite/heddle/docs/scenes-weaves.md), with the scenes at
 * {@code AFTER_BLOCK_ENTITIES}. Each is kept on the graphics card as {@link BodyDraw} keeps a body: in the block format, relative
 * to its anchor in world axes, its light and shade baked in, moved to its place by the shader's {@code ChunkOffset}, so the game's
 * fog falls on it. All of a frame's weaves share one set-up of the game's cut-out type, as a layer of terrain sections does: the one
 * without shrunken textures, in which a thin ring falls below the alpha limit and is gone from a few blocks away. Which
 * buffer is built anew is {@link WeaveRows}' to say; all are when the light, the resources or the vertex format change.
 *
 * <p>One that throws is left out until its scene is removed (logged). Client thread only. Internal.
 */
final class WeaveDraw {

    private static final Logger LOG = LogUtils.getLogger();
    /** Blocks past which a weave is not drawn: one place of a sheet of mail is far under a pixel there. */
    static final double REACH = 64;
    private static final long LIGHT_TICKS = 4;
    private static final long PROBE_NANOS = 1_000_000_000L;

    private final Map<ResourceLocation, List<BakedQuad>> quads = new HashMap<>();
    private final List<WeaveState> now = new ArrayList<>();
    private ByteBufferBuilder bytes;
    private VertexFormat probed;
    private long lastProbe;
    private int generation;

    /** Every buffer is built anew at its next frame (a resource reload moved the atlas and baked the models again). */
    void invalidate() {
        generation++;
        quads.clear();
    }

    /** Draws every weave of these scenes. */
    void draw(final Minecraft mc, final RenderLevelStageEvent event, final ClientFrames frames, final List<SceneService.Shown> scenes, final Vec3 cam) {
        now.clear();
        for (final SceneService.Shown s : scenes) {
            s.settleWeaves();
            for (final WeaveState w : s.weaves.values()) w.seen = false;
            if (s.failed) continue;
            for (final Drawing d : s.scene.drawings()) if (d instanceof Drawing.Weave w) ready(event, frames, s, w, cam);
            for (final Drawing d : s.local.values()) if (d instanceof Drawing.Weave w) ready(event, frames, s, w, cam);
        }
        if (now.isEmpty()) return;
        final RenderType type = RenderType.cutout();
        type.setupRenderState();
        final ShaderInstance shader = RenderSystem.getShader();
        try {
            if (shader == null) return;
            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, event.getModelViewMatrix(), event.getProjectionMatrix(), mc.getWindow());
            shader.apply();
            for (final WeaveState w : now) {
                if (shader.CHUNK_OFFSET != null) {
                    final Vec3 o = w.posed.origin().subtract(cam);
                    shader.CHUNK_OFFSET.set((float) o.x, (float) o.y, (float) o.z);
                    shader.CHUNK_OFFSET.upload();
                }
                draw(w.rest);
                draw(w.row);
            }
        } finally {
            if (shader != null) {
                if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(0F, 0F, 0F);   // as BodyDraw leaves it, and for its reason
                shader.clear();
            }
            VertexBuffer.unbind();
            type.clearRenderState();
        }
    }

    private static void draw(final VertexBuffer buffer) {
        if (buffer == null) return;
        buffer.bind();
        buffer.draw();
    }

    /** Lays one weave at its place and builds what has changed of it, if it is in sight. */
    private void ready(final RenderLevelStageEvent event, final ClientFrames frames, final SceneService.Shown s, final Drawing.Weave w, final Vec3 cam) {
        final WeaveState state = s.weaves.computeIfAbsent(w.key(), k -> new WeaveState());
        if (state.failed) return;
        final Optional<AnchorFrame.Frame> anchor = frames.frame(s.scene.target(), w.at());
        if (anchor.isEmpty() || anchor.get().origin().distanceToSqr(cam) > REACH * REACH) return;
        try {
            state.lay(w, anchor.get());
            if (!event.getFrustum().isVisible(state.bounds)) return;
            probeFormat();
            build(frames, s, state, w, anchor.get());
            state.seen = true;
            now.add(state);
        } catch (final RuntimeException e) {
            state.close();
            state.failed = true;
            dropBytes();   // a build that threw leaves its vertices there, which the next would start with
            LOG.error("Heddle: drawing the weave {} of scene {} at {} failed; it is left out until that scene is removed", w.key(), s.id, s.scene.target(), e);
        }
    }

    private void build(final ClientFrames frames, final SceneService.Shown s, final WeaveState state, final Drawing.Weave w, final AnchorFrame.Frame anchor) {
        final long tick = frames.level().getGameTime();
        if (state.lastLightTick == Long.MIN_VALUE || tick - state.lastLightTick >= LIGHT_TICKS || tick < state.lastLightTick) {
            state.lastLightTick = tick;
            state.light = SceneDraw.light(frames, s.scene.target(), w.at(), anchor);
        }
        final long baked = state.light & 0xFFFFFFFFL | (long) generation << 32;
        if (state.cloth == w && state.baked == baked) return;   // the same form as last frame: nothing to compare
        if (state.baked != baked || state.cloth == null || !state.cloth.sameCloth(w)) state.rows.forget();
        final byte[] places = w.places();
        final WeaveRows.Build build = state.rows.show(places, w.columns());
        final int own = state.rows.own();
        if (build == WeaveRows.Build.ALL) state.rest = upload(frames.level(), state, w, places, state.rest, 0, w.rows(), own);
        if (build != WeaveRows.Build.NOTHING) state.row = own < 0 ? closed(state.row) : upload(frames.level(), state, w, places, state.row, own, own + 1, -1);
        state.cloth = w;
        state.baked = baked;
    }

    private static VertexBuffer closed(final VertexBuffer buffer) {
        if (buffer != null) buffer.close();
        return null;
    }

    /** Builds the rows from {@code from} up to {@code to} but {@code without} into a buffer; null when they show nothing. */
    private VertexBuffer upload(final ClientLevel level, final WeaveState state, final Drawing.Weave w, final byte[] places, final VertexBuffer into, final int from, final int to, final int without) {
        final BufferBuilder out = new BufferBuilder(bytes(), VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        final PropPose p = w.pose();
        final PoseStack pose = new PoseStack();
        pose.mulPose(state.posed.rotation());
        pose.scale(p.scale(), p.scale(), p.scale());
        pose.translate(-p.pivot().x, -p.pivot().y, -p.pivot().z);
        final float[] shades = new float[Direction.values().length];
        for (final Direction d : Direction.values()) {
            final Vector3f n = pose.last().transformNormal(d.getStepX(), d.getStepY(), d.getStepZ(), new Vector3f());
            shades[d.ordinal()] = level.getShade(Direction.getNearest(n.x, n.y, n.z), true);
        }
        for (int row = from; row < to; row++) {
            if (row == without) continue;
            final float shift = (row % 2 == 0 ? -w.stagger() : w.stagger()) / 2;
            for (int c = 0; c < w.columns(); c++) {
                final byte model = places[row * w.columns() + c];
                if (model == Drawing.Weave.NONE) continue;
                pose.pushPose();
                pose.translate(c + shift, 0, row);
                for (final BakedQuad q : quads(w.models().get(model))) {
                    final float shade = q.isShade() ? shades[q.getDirection().ordinal()] : 1;
                    out.putBulkData(pose.last(), q, shade, shade, shade, 1, state.light, OverlayTexture.NO_OVERLAY);
                }
                pose.popPose();
            }
        }
        final MeshData mesh = out.build();
        if (mesh == null) return closed(into);
        final VertexBuffer buffer = into == null ? new VertexBuffer(VertexBuffer.Usage.DYNAMIC) : into;
        buffer.bind();
        buffer.upload(mesh);   // closes the mesh
        VertexBuffer.unbind();
        return buffer;
    }

    /** A model's faces, kept until the resources are read again. */
    private List<BakedQuad> quads(final ResourceLocation id) {
        return quads.computeIfAbsent(id, k -> {
            final BakedModel model = Minecraft.getInstance().getModelManager().getModel(ModelResourceLocation.standalone(k));
            final List<BakedQuad> all = new ArrayList<>();
            final RandomSource random = RandomSource.create(42);
            for (final Direction d : Direction.values()) all.addAll(model.getQuads(null, d, random, ModelData.EMPTY, null));
            all.addAll(model.getQuads(null, null, random, ModelData.EMPTY, null));
            return List.copyOf(all);
        });
    }

    private ByteBufferBuilder bytes() {
        if (bytes == null) bytes = new ByteBufferBuilder(1 << 16);
        return bytes;
    }

    private void dropBytes() {
        if (bytes != null) bytes.close();
        bytes = null;
    }

    /** About once a second, whether a shader pack was switched on or off: Iris builds the block format longer while one is ({@link BodyDraw}). */
    private void probeFormat() {
        final long at = System.nanoTime();
        if (probed != null && at - lastProbe < PROBE_NANOS) return;
        lastProbe = at;
        final BufferBuilder probe = new BufferBuilder(bytes(), VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        for (int i = 0; i < 4; i++) probe.addVertex(0, 0, 0).setColor(-1).setUv(0, 0).setLight(0).setNormal(0, 1, 0);
        try (MeshData m = probe.buildOrThrow()) {
            final VertexFormat f = m.drawState().format();
            if (probed != null && !probed.equals(f)) generation++;
            probed = f;
        }
    }
}
