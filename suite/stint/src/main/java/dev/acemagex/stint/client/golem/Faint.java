package dev.acemagex.stint.client.golem;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;

/** Draws an item see-through: every colour written passes through with less alpha. */
record Faint(VertexConsumer to, float alpha) implements VertexConsumer {

    static MultiBufferSource through(final MultiBufferSource buffers, final float alpha) {
        return type -> new Faint(buffers.getBuffer(Sheets.translucentItemSheet()), alpha);
    }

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
