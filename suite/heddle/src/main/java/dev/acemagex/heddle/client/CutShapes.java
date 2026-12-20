package dev.acemagex.heddle.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/**
 * The shapes of a frame's props, drawings and bodies, to be cut out of the face outlines' picture (0.18.2, B-207; the
 * author: "The outline should not draw in front of spikes/the web"). {@link SceneDraw#record} writes the scenes into it
 * as it draws them; only each quad's place, texture and whether it shows at all are kept. {@link #draw} then draws them
 * in plain shaders (no format a shader pack extends), each with the texture its own render type binds, so a cutout
 * model's clear pixels cut nothing. The caller has set the blend and depth that do the cutting. Client thread only.
 * Internal.
 */
final class CutShapes implements MultiBufferSource {

    /** A vertex fainter than this cuts nothing: the game's own shaders drop a pixel under 0.1. */
    static final int FAINTEST = 26;

    private final Map<RenderType, Quads> byType = new LinkedHashMap<>();

    @Override
    public VertexConsumer getBuffer(final RenderType type) {
        // glint lies on a model already here; lines and other modes are no prop's surface. Both are taken and left out.
        if (type.mode() != VertexFormat.Mode.QUADS || type.toString().contains("glint")) return new Quads(false);
        return byType.computeIfAbsent(type, t -> new Quads(t.format().contains(VertexFormatElement.UV0)));
    }

    boolean isEmpty() {
        return byType.values().stream().allMatch(q -> q.alpha.isEmpty());
    }

    /** One type's quads and the texture it is drawn with (0 for a plain coloured one). */
    record Batch(Quads quads, int texture) { }

    /**
     * Each type's texture, read by setting the type up and clearing it again. That moves the bound framebuffer and the
     * drawing state, so it is called before the picture is bound, never between binding and drawing.
     */
    List<Batch> batches() {
        final List<Batch> out = new ArrayList<>();
        for (final Map.Entry<RenderType, Quads> e : byType.entrySet()) {
            final Quads q = e.getValue();
            if (q.alpha.isEmpty()) continue;
            int texture = 0;
            if (q.textured) {
                e.getKey().setupRenderState();
                try {
                    texture = RenderSystem.getShaderTexture(0);
                } finally {
                    e.getKey().clearRenderState();
                }
            }
            out.add(new Batch(q, texture));
        }
        return out;
    }

    /** Draws the batches as opaque shapes; blend, depth and cull are the caller's. */
    static void draw(final List<Batch> batches) {
        for (final Batch b : batches) {
            final Quads q = b.quads;
            if (q.textured) {
                RenderSystem.setShaderTexture(0, b.texture);
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            } else {
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
            }
            final BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                    q.textured ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR);
            for (int first = 0; first + 3 < q.alpha.size(); first += 4) {
                if (!q.shows(first)) continue;
                for (int i = first; i < first + 4; i++) {
                    final VertexConsumer v = out.addVertex(q.place.getFloat(i * 3), q.place.getFloat(i * 3 + 1), q.place.getFloat(i * 3 + 2));
                    if (q.textured) v.setUv(q.uv.getFloat(i * 2), q.uv.getFloat(i * 2 + 1));
                    v.setColor(0xFFFFFFFF);
                }
            }
            final MeshData mesh = out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        }
    }

    /** Takes vertices as the game's writers give them and keeps place, texture coordinates and alpha. */
    static final class Quads implements VertexConsumer {
        final boolean textured;
        final FloatArrayList place = new FloatArrayList();
        final FloatArrayList uv = new FloatArrayList();
        final IntArrayList alpha = new IntArrayList();

        Quads(final boolean textured) {
            this.textured = textured;
        }

        /** Whether the quad starting at this vertex shows at all: some corner of it is not too faint. */
        boolean shows(final int first) {
            for (int i = first; i < first + 4; i++) if (alpha.getInt(i) >= FAINTEST) return true;
            return false;
        }

        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            // a hair toward the camera (places are relative to it), so a shape is never lost against the depth of the surface it lies on
            place.add(x * GuideDraw.VIEW_PULL);
            place.add(y * GuideDraw.VIEW_PULL);
            place.add(z * GuideDraw.VIEW_PULL);
            uv.add(0F);
            uv.add(0F);
            alpha.add(255);
            return this;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            alpha.set(alpha.size() - 1, a);
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            uv.set(uv.size() - 2, u);
            uv.set(uv.size() - 1, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return this;
        }
    }
}
