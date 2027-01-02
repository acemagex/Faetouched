package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;

/** Draws an item see-through: whatever its model asks for goes through a translucent sheet with its alpha scaled, and an enchanted one doesn't shine. */
record Pale(VertexConsumer to, float alpha) implements VertexConsumer {

    static MultiBufferSource through(final MultiBufferSource buffers, final float alpha) {
        return type -> {
            final RenderType sheet = type == Sheets.translucentCullBlockSheet() ? type : Sheets.translucentItemSheet();
            return new Pale(buffers.getBuffer(sheet), type.toString().contains("glint") ? 0 : alpha);
        };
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
