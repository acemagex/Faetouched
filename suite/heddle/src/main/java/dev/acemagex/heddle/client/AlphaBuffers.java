package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;

/**
 * A ghost prop's buffers (suite/heddle/docs/scenes-props-and-drawings.md): every type a block or item model asks for is drawn through a
 * translucent sheet of the block atlas, glint is dropped, and each vertex's alpha is scaled. Client thread. Internal.
 */
final class AlphaBuffers {

    private AlphaBuffers() {
    }

    static MultiBufferSource ghost(final MultiBufferSource base, final float alpha) {
        return type -> {
            if (type.toString().contains("glint")) return new Nothing();
            final RenderType to = type == Sheets.translucentCullBlockSheet() ? type : Sheets.translucentItemSheet();
            return new Alpha(base.getBuffer(to), alpha);
        };
    }

    /** A consumer that scales the alpha of every colour written through it. */
    record Alpha(VertexConsumer to, float alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            to.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            to.setColor(r, g, b, Math.round(a * alpha));
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            to.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            to.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            to.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            to.setNormal(x, y, z);
            return this;
        }
    }

    /**
     * Draws nothing at all: a prop's first drawing, to see whether it throws (0.24.1). Each buffer is an object of its own:
     * an enchanted item joins the glint's with its own, and the game refuses to join one with itself.
     */
    static final MultiBufferSource NOWHERE = type -> new Nothing();

    /** Takes vertices and draws nothing (glint on a ghost). */
    private static final class Nothing implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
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
