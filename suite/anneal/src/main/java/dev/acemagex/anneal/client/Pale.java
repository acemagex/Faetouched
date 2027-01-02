package dev.acemagex.anneal.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;

/**
 * Draws an item see-through: whatever its model asks for goes through a translucent sheet of the block atlas with its alpha scaled. An
 * enchanted one doesn't shine: its shine goes nowhere, since the game writes it together with the item, and both into one sheet would spoil it.
 */
record Pale(@Nullable VertexConsumer to, float alpha) implements VertexConsumer {

    static MultiBufferSource through(final MultiBufferSource buffers, final float alpha) {
        return type -> {
            if (type.toString().contains("glint")) return new Pale(null, 0);
            final RenderType sheet = type == Sheets.translucentCullBlockSheet() ? type : Sheets.translucentItemSheet();
            return new Pale(buffers.getBuffer(sheet), alpha);
        };
    }

    @Override
    public VertexConsumer addVertex(final float x, final float y, final float z) {
        if (to != null) to.addVertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
        if (to != null) to.setColor(r, g, b, Math.round(a * alpha));
        return this;
    }

    @Override
    public VertexConsumer setUv(final float u, final float v) {
        if (to != null) to.setUv(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv1(final int u, final int v) {
        if (to != null) to.setUv1(u, v);
        return this;
    }

    @Override
    public VertexConsumer setUv2(final int u, final int v) {
        if (to != null) to.setUv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer setNormal(final float x, final float y, final float z) {
        if (to != null) to.setNormal(x, y, z);
        return this;
    }
}
