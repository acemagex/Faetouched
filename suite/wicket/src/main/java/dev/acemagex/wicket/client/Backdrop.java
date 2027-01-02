package dev.acemagex.wicket.client;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.picture.Brush;
import dev.acemagex.wicket.picture.Night;
import dev.acemagex.wicket.picture.Painting;
import dev.acemagex.wicket.picture.Rise;
import dev.acemagex.wicket.room.Building;
import java.io.IOException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.FastColor;
import net.neoforged.fml.ModList;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * The castle by night behind {@link WakingScreen} and {@link CastleMenu}. Its three sheets are painted at the first picture and
 * then kept: under one megabyte on the graphics card. A picture is about a dozen draws in the pixels of the screen, not of the
 * interface, so the castle keeps its size whatever the size of the letters.
 *
 * <p>A castle that brings a picture of its own ({@link Sheets}) is shown in that one: seven sheets, some 12 MB at 880 by 480, kept as
 * well, since the sky over that castle is painted with them ({@link Vault}). The mist, the menu's night and its windows stay those of
 * {@link Night}.
 */
final class Backdrop implements Brush {

    private static final Logger LOG = LogUtils.getLogger();
    private static Backdrop only;

    private final Night night = new Night(this);
    /** Of which castle, as that one describes itself. */
    private String of = "";
    /** Null where the castle brings none. */
    private final Sheets own = own();
    private final DynamicTexture castle = texture(Painting.castle(), Painting.WIDE, Painting.HIGH, false);
    private final DynamicTexture mist = texture(Painting.mist(), Painting.MIST_WIDE, Painting.MIST_HIGH, true);
    private final DynamicTexture glow = texture(Painting.glow(), Painting.GLOW, Painting.GLOW, true);
    private final Matrix4f at = new Matrix4f();
    private Sheet sheet;
    private BufferBuilder batch;
    private long before = Util.getNanos(), grown = before;
    private double seconds;

    private Backdrop() {
    }

    /** One that can't be shown is no reason to have no castle. */
    private Sheets own() {
        final Building.Picture p = Building.picture(Minecraft.getInstance().gameDirectory.toPath(), WicketConfig.WHICH.get(), ModList.get()::isLoaded);
        if (p.files().isEmpty()) return null;
        try {
            final long begun = Util.getNanos();
            final Sheets s = new Sheets(p.files());
            of = p.of();
            LOG.info("Wicket: the castle's own picture is there after {} ms", (Util.getNanos() - begun) / 1_000_000);
            return s;
        } catch (final IOException | RuntimeException x) {
            LOG.error("Wicket: the castle's own picture can't be shown, so Wicket's is", x);
            return null;
        }
    }

    /** Painted when it is first asked for, on the thread that draws. */
    static Backdrop get() {
        if (only == null) only = new Backdrop();
        return only;
    }

    /**
     * Whether the picture can become this castle. The castle's server chooses for itself, by the mods it has and by the files as they
     * are when it starts, so now and then it has another one.
     *
     * @param castle what that one says of itself ({@link Building#words})
     */
    boolean isOf(final String castle) {
        return own == null || of.equals(castle);
    }

    /** The soft round light, for whoever draws it into the world. */
    int glow() {
        return glow.getId();
    }

    /** Seconds of pictures so far, for what moves with them. After a hitch it goes on from where it stood, so nothing jumps. */
    double seconds() {
        return seconds;
    }

    /** The same for what is drawn while no picture is: it goes on with each look. */
    double now() {
        tick();
        return seconds;
    }

    /** The castle's own, or null. */
    Sheets sheets() {
        return own;
    }

    /** The whole picture: the castle as far as {@code progress} says, and no faster than the eye likes. */
    void waking(final GuiGraphics g, final Rise rise, final double progress) {
        tick();
        // of its own: the sky of the castle under it may have asked for the time in the same picture
        final double since = Math.clamp((before - grown) / 1e9, 0, 0.1);
        grown = before;
        final double shown = rise.step(progress, since);
        paint(g, () -> castle(shown));
    }

    private void castle(final double shown) {
        if (own == null) {
            night.draw(wide(), high(), shown, seconds);
            return;
        }
        own.draw(at, wide(), high(), shown, seconds);
        own.scene().draw(this, wide(), high(), shown, seconds);
    }

    /** How much an eye sees from top to bottom, in degrees, for which the real castle is as large as the one in the picture. */
    double field(final double wide, final double high) {
        return own == null ? Night.field(wide, high) : own.scene().field(wide, high);
    }

    /** How that eye looks, in the game's degrees. */
    double pitch(final double wide, final double high) {
        return own == null ? Night.pitch(wide, high) : own.scene().pitch();
    }

    /** Where the words begin, as a part of the height. */
    double words() {
        return own == null ? Night.WORDS : own.scene().words();
    }

    /** The night over a room of the castle, or over the castle from outside where no room is. {@code there} is how much of it, 0 to 1. */
    void veil(final GuiGraphics g, final boolean room, final double there) {
        tick();
        paint(g, () -> {
            if (!room) castle(1);
            night.veil(wide(), high(), seconds, room ? there : 1);
        });
    }

    /** The picture's mist over the real castle, 0 to 1. */
    void haze(final GuiGraphics g, final double there) {
        tick();
        paint(g, () -> night.haze(wide(), high(), seconds, there));
    }

    /** One window of the castle at a place of the interface, dark or lit or between, with its light around it. */
    void window(final GuiGraphics g, final int x, final int y, final double lit) {
        paint(g, () -> night.window(x * scale(), y * scale(), Math.max(1, Math.floor(scale())), lit, seconds));
    }

    private void tick() {
        final long now = Util.getNanos();
        seconds += Math.clamp((now - before) / 1e9, 0, 0.1);
        before = now;
    }

    private static double wide() {
        return Minecraft.getInstance().getWindow().getWidth();
    }

    private static double high() {
        return Minecraft.getInstance().getWindow().getHeight();
    }

    private static double scale() {
        return Minecraft.getInstance().getWindow().getGuiScale();
    }

    private void paint(final GuiGraphics g, final Runnable drawing) {
        // what was drawn before lies below
        g.flush();
        final float small = (float) (1 / scale());
        at.set(g.pose().last().pose()).scale(small, small, 1);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        drawing.run();
        finish();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    @Override
    public void take(final Sheet next) {
        finish();
        sheet = next;
        if (next == Sheet.PLAIN) {
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0, (next == Sheet.CASTLE ? castle : next == Sheet.MIST ? mist : glow).getId());
        }
        if (soft()) RenderSystem.blendFunc(SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_COLOR);
        else RenderSystem.defaultBlendFunc();
        batch = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, next == Sheet.PLAIN ? DefaultVertexFormat.POSITION_COLOR : DefaultVertexFormat.POSITION_TEX_COLOR);
    }

    private boolean soft() {
        return sheet == Sheet.MIST || sheet == Sheet.GLOW;
    }

    private void finish() {
        if (batch == null) return;
        final MeshData mesh = batch.build();
        batch = null;
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    @Override
    public void patch(final double left, final double top, final double right, final double bottom, final double u0, final double v0, final double u1, final double v1, final int topLeft, final int topRight, final int bottomLeft, final int bottomRight) {
        corner(left, top, u0, v0, topLeft);
        corner(left, bottom, u0, v1, bottomLeft);
        corner(right, bottom, u1, v1, bottomRight);
        corner(right, top, u1, v0, topRight);
    }

    private void corner(final double x, final double y, final double u, final double v, final int colour) {
        final VertexConsumer c = batch.addVertex(at, (float) x, (float) y, 0);
        if (sheet != Sheet.PLAIN) c.setUv((float) u, (float) v);
        final int a = colour >>> 24;
        // a soft sheet carries its strength in the colour: the game's shader throws away whatever is less than a tenth there
        if (soft()) c.setColor((colour >> 16 & 255) * a / 255, (colour >> 8 & 255) * a / 255, (colour & 255) * a / 255, 255);
        else c.setColor(colour);
    }

    private static DynamicTexture texture(final int[] argb, final int wide, final int high, final boolean soft) {
        final NativeImage image = new NativeImage(wide, high, false);
        for (int i = 0; i < argb.length; i++) {
            final int a = argb[i] >>> 24;
            image.setPixelRGBA(i % wide, i / wide, soft ? FastColor.ABGR32.color(255, a, a, a) : FastColor.ABGR32.fromArgb32(argb[i]));
        }
        final DynamicTexture texture = new DynamicTexture(image);
        texture.setFilter(soft, false);
        // the graphics card has it now
        texture.setPixels(null);
        return texture;
    }
}
