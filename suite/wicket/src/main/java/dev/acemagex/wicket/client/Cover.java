package dev.acemagex.wicket.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Behind an open screen lies the room alone. Some mods draw their things right before the screen, where no event refuses them
 * (JourneyMap its round map). So the finished picture of the room is kept, and laid over what they drew as the screen begins.
 */
final class Cover {

    private RenderTarget room;
    private boolean kept;

    /** The room is drawn, and nothing over it but what the castle allows. */
    void keep(final GuiGraphics g) {
        g.flush();
        final RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (room == null) room = new TextureTarget(main.width, main.height, false, Minecraft.ON_OSX);
        else if (room.width != main.width || room.height != main.height) room.resize(main.width, main.height, Minecraft.ON_OSX);
        copy(main, room);
        kept = true;
    }

    /** Screens can lie on one another: only what comes before the first of them is covered. */
    void lay(final GuiGraphics g) {
        if (!kept) return;
        kept = false;
        g.flush();
        final RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (main.width != room.width || main.height != room.height) return;
        copy(room, main);
        // as the game left it for the screen
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    void free() {
        kept = false;
        if (room == null) return;
        room.destroyBuffers();
        room = null;
    }

    private static void copy(final RenderTarget from, final RenderTarget to) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
    }
}
