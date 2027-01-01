package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.wicket.client.door.Leaving;
import dev.acemagex.wicket.client.flight.Cover;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/**
 * The world as it was last seen, standing still over all of the game's screens while it is saved and the castle takes the player
 * back. It melts into the hall.
 */
final class LastSight implements Leaving.Picture {

    private static final double MELTS = 0.15, WORDS_COME = 0.3;
    /** So long the way back may take before the line at the foot says what Escape does, in seconds. */
    private static final double LONG = 5;
    /** Nothing may cover the game for longer, whatever went wrong. */
    private static final double LONGEST = 90;

    private final Component saving = Component.translatable("wicket.leaving.saving"), escape = Component.translatable("wicket.waking.escape");
    private final Cover world = new Cover();
    private boolean here;
    private long since, melting;

    LastSight() {
        // over whatever else is drawn at the end of a picture
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RenderFrameEvent.Post.class, e -> {
            if (here) paint();
        });
    }

    boolean isHere() {
        return here && melting == 0;
    }

    @Override
    public void keep() {
        final Minecraft mc = Minecraft.getInstance();
        world.keep();
        here = true;
        since = Util.getNanos();
        melting = 0;
        // mods have a lot to do before the game draws again, and the menu would stand there until then
        paint();
        mc.getMainRenderTarget().unbindWrite();
        mc.getMainRenderTarget().blitToScreen(mc.getWindow().getWidth(), mc.getWindow().getHeight());
        mc.getWindow().updateDisplay();
    }

    @Override
    public void melt() {
        if (here && melting == 0) melting = Util.getNanos();
    }

    @Override
    public void drop() {
        here = false;
        world.free();
    }

    private void paint() {
        final long now = Util.getNanos();
        final double there = melting == 0 ? 1 : 1 - (now - melting) / 1e9 / MELTS, seconds = (now - since) / 1e9;
        if (there <= 0 || seconds > LONGEST) {
            drop();
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        final Window w = mc.getWindow();
        final int wide = w.getGuiScaledWidth(), high = w.getGuiScaledHeight();
        mc.getMainRenderTarget().bindWrite(true);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, (float) (w.getWidth() / w.getGuiScale()), (float) (w.getHeight() / w.getGuiScale()), 0, 1000, 3000), VertexSorting.ORTHOGRAPHIC_Z);
        final Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.identity().translation(0, 0, -2000);
        RenderSystem.applyModelViewMatrix();
        final GuiGraphics g = new GuiGraphics(mc, mc.renderBuffers().bufferSource());
        world.over(g, there);
        // the game takes the very faintest letters for full
        final double words = Math.min(there, seconds / WORDS_COME);
        if (words >= 0.05) {
            final int colour = WakingScreen.FOOT & 0xFFFFFF | (int) (255 * words) << 24;
            g.drawCenteredString(mc.font, melting == 0 && seconds > LONG ? escape : saving, wide / 2, high - 16, colour);
        }
        g.flush();
        view.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
    }
}
