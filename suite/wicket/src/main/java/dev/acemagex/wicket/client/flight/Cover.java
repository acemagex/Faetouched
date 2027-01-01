package dev.acemagex.wicket.client.flight;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * Behind an open screen lies the room alone. Some mods draw their things right before the screen, where no event refuses them
 * (JourneyMap its round map). So the finished picture of the room is kept, and laid over what they drew as the screen begins.
 * The flights lay one over another picture by degrees.
 */
public final class Cover {

    private RenderTarget room;
    private boolean kept;

    /** The room is drawn, and nothing over it but what the castle allows. */
    public void keep(final GuiGraphics g) {
        g.flush();
        keep();
    }

    /** The picture as it is now. Between two pictures that is the last one, whole. */
    public void keep() {
        final RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (room == null) room = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        else if (room.width != main.width || room.height != main.height) room.resize(main.width, main.height, Minecraft.ON_OSX);
        copy(main, room);
        kept = true;
    }

    /** Screens can lie on one another: only what comes before the first of them is covered. */
    public void lay(final GuiGraphics g) {
        if (!kept) return;
        kept = false;
        g.flush();
        final RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (main.width != room.width || main.height != room.height) return;
        copy(room, main);
        // as the game left it for the screen
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /** Over whatever was drawn since, from 0 (not at all) to 1. It stays kept. */
    public void over(final GuiGraphics g, final double there) {
        final int k = (int) Math.round(255 * Math.min(1, there));
        if (!kept || k <= 0) return;
        g.flush();
        final RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        // how opaque it is was left there by the game or a shader pack, and the shader below throws away what is less than a tenth
        room.bindWrite(false);
        RenderSystem.colorMask(false, false, false, true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(GlConst.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.clearColor(0, 0, 0, 0);
        main.bindWrite(true);
        final float small = (float) (1 / Minecraft.getInstance().getWindow().getGuiScale());
        final Matrix4f at = new Matrix4f(g.pose().last().pose()).scale(small, small, 1);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        // what lies there loses as much as this one then adds, so that both together are never too dark or too bright
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        sheet(at, main.width, main.height, false, 0, k);
        RenderSystem.blendFunc(SourceFactor.ONE, DestFactor.ONE);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, room.getColorTextureId());
        sheet(at, main.width, main.height, true, k, 255);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /** All of the screen, in its own pixels. A picture of the graphics card's begins at the bottom. */
    private static void sheet(final Matrix4f at, final int wide, final int high, final boolean picture, final int grey, final int alpha) {
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, picture ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR);
        for (final int[] c : new int[][] {{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
            final VertexConsumer v = b.addVertex(at, c[0] * wide, c[1] * high, 0);
            if (picture) v.setUv(c[0], 1 - c[1]);
            v.setColor(grey, grey, grey, alpha);
        }
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    public void free() {
        kept = false;
        if (room == null) return;
        // the game lets go of what it draws into along with it, and the flights end when a picture has just begun: its walls would go nowhere
        final int into = GlStateManager.getBoundFramebuffer();
        room.destroyBuffers();
        room = null;
        GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, into);
    }

    private static void copy(final RenderTarget from, final RenderTarget to) {
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GlConst.GL_COLOR_BUFFER_BIT, GlConst.GL_NEAREST);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
    }
}
