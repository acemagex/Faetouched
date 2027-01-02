package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.wicket.client.flight.Air;
import dev.acemagex.wicket.flight.Plan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4fStack;

/**
 * What isn't made of blocks out there: the light around the castle's moon, the same as in the painted picture, and the mist on the
 * lake. Whoever goes too far sees nothing but mist, and then the castle's server has led them back into the hall ({@code room.Room}).
 */
final class Outside {

    /** Over so many blocks the mist grows thick, and how much of it goes in a tick once one is back. */
    private static final double DEEP = 18, GOES = 0.04;
    /** Thick a little before one is led back: the server hears of a step later than it is seen. */
    private static final double EARLY = 3;
    /** The same for whoever falls, which is quicker: about a second of it. */
    private static final double FALLS = 22, FALLS_EARLY = 8;

    private static Plan plan;
    private static double mist, before;

    private Outside() {
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick());
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, Outside::moonlight);
    }

    /** @param castle the one that the player has come into; null if it doesn't say what it is like
     *  @param sky    null without a picture to paint it from */
    static void begin(final Plan castle, final Vault sky) {
        plan = castle;
        Air.enter(castle, sky);
        mist = before = 0;
    }

    private static void tick() {
        final LocalPlayer p = Minecraft.getInstance().player;
        before = mist;
        final boolean here = plan != null && p != null && Air.isHere();
        final double far = !here || plan.roam() == 0 ? 0 : Math.clamp((plan.away(p.getX(), p.getZ()) - plan.roam() + EARLY) / DEEP + 1, 0, 1);
        final double low = here ? Math.clamp((plan.deep() - p.getY() + FALLS_EARLY) / FALLS + 1, 0, 1) : 0, there = Math.max(far, low);
        mist = Math.max(there, mist - GOES);
    }

    /** Over the land and under all words. */
    static void paint(final GuiGraphics g, final float partialTick) {
        final int a = (int) Math.round(255 * (before + (mist - before) * partialTick));
        if (a > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), a << 24 | Air.mist());
    }

    /** After all else, on the finished picture, so that it works with a shader pack too. What stands before the moon stands before its light. */
    private static void moonlight(final RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        final Plan castle = Air.castle();
        if (castle == null || castle.moon() == null || castle.moon().shines().isEmpty()) return;
        final Plan.Moon m = castle.moon();
        final Vec3 to = new Vec3(m.x(), m.y(), m.z()).subtract(e.getCamera().getPosition());
        // before the ball, not in its middle: there it would hide its own light
        final double far = to.length(), near = far - m.radius() - 1;
        if (near < m.radius()) return;
        final Vec3 ahead = to.normalize(), right = ahead.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(ahead), middle = ahead.scale(near);
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (final Plan.Shine s : m.shines()) {
            final Vec3 r = right.scale(s.half() * near / far), u = up.scale(s.half() * near / far);
            // its strength lies in the colour, as in the picture (Backdrop)
            final int red = (int) ((s.colour() >> 16 & 255) * s.strength()), green = (int) ((s.colour() >> 8 & 255) * s.strength()), blue = (int) ((s.colour() & 255) * s.strength());
            for (int i = 0; i < 4; i++) {
                final int x = i == 1 || i == 2 ? 1 : 0, y = i >> 1;
                b.addVertex(middle.add(r.scale(2 * x - 1)).add(u.scale(2 * y - 1)).toVector3f()).setUv(x, y).setColor(red, green, blue, 255);
            }
        }
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(e.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(e.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, Backdrop.get().glow());
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
