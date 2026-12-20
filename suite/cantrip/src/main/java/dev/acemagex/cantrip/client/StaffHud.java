package dev.acemagex.cantrip.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.acemagex.cantrip.cast.HandCount;
import dev.acemagex.cantrip.cast.Messages.FaceView;
import dev.acemagex.cantrip.cast.Timings;
import dev.acemagex.cantrip.engine.ResolvedSpell;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The staff's four faces beside the hotbar [contract 3.7], while the attuned staff is in either hand. */
final class StaffHud {

    private static final int CELL = 20;
    private static final int GAP = 1;
    /** Whether an icon is there, by its texture; asked of the resources once, and again after they are loaded anew. */
    private static final Map<ResourceLocation, Boolean> ICONS = new HashMap<>();
    private static boolean broken;

    private StaffHud() {
    }

    static void forgetIcons() {
        ICONS.clear();
        broken = false;
    }

    static void render(final GuiGraphics g, final DeltaTracker delta) {
        if (broken) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator() || !ClientConfig.SHOWN.get() || CastClient.HAND.faces().isEmpty() || CastClient.held().isEmpty()) return;
        g.pose().pushPose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            draw(g, mc);
        } catch (final RuntimeException | LinkageError e) {
            broken = true;                                                                // until the resources are loaded anew
            CantripClient.guard("drawing the staff on the HUD", () -> { throw e; });
        } finally {
            g.flush();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
        CastClient.TIMINGS.seen(Timings.What.HUD, System.nanoTime());
    }

    private static void draw(final GuiGraphics g, final Minecraft mc) {
        final HandCount hand = CastClient.HAND;
        final int n = hand.faces().size();
        final float scale = ClientConfig.SCALE.get().floatValue();
        final int width = n * (CELL + GAP) - GAP;
        // Past the off hand's slot (29 wide, beside the hotbar's 91 from the middle), whichever side it is on.
        final float x = ClientConfig.SIDE.get() == ClientConfig.Side.LEFT ? g.guiWidth() / 2F - 91 - 29 - 3 - width * scale : g.guiWidth() / 2F + 91 + 29 + 3;
        g.pose().translate(x + ClientConfig.DX.get(), g.guiHeight() - (CELL + 3) * scale + ClientConfig.DY.get(), 0);
        g.pose().scale(scale, scale, 1);
        final long now = CastClient.now();
        for (int i = 0; i < n; i++) {
            g.pose().pushPose();
            try {
                g.pose().translate(i * (CELL + GAP), 0, 0);
                face(g, mc, hand, i, now);
            } finally {
                g.pose().popPose();
            }
        }
        final int recovery = hand.recovery(now);
        if (recovery > 0) {
            final int of = Math.max(recovery, hand.faces().stream().mapToInt(FaceView::recovery).max().orElse(1));
            g.fill(0, CELL + 1, Math.round(width * (float) recovery / of), CELL + 2, 0xFFE8E8E8);
        }
        if (CastClient.droppedLately() && now / 3 % 2 == 0) g.drawString(mc.font, "!", width - 3, -10, 0xFFFF5555);
    }

    private static void face(final GuiGraphics g, final Minecraft mc, final HandCount hand, final int i, final long now) {
        final FaceView f = hand.faces().get(i);
        final boolean selected = i == CastClient.selected();
        g.fill(0, 0, CELL, CELL, 0x90101010);
        if (f.spell().isPresent()) {
            icon(g, mc, f.spell().get(), "spell", f.colour(), 2, 2, 16);
            final int ready = hand.readyIn(i, now);
            if (ready > 0 && f.cooldown() > 0) g.fill(2, 18 - Math.min(16, Math.round(16F * ready / f.cooldown())), 18, 18, 0xA0000000);
            final int left = hand.current(i);
            if (left <= 0) g.fill(2, 2, 18, 18, 0xA0200000);
            f.glyph().ifPresent(glyph -> {
                g.flush();                                                                // what waits is not dimmed with it
                if (f.design() != ResolvedSpell.Design.DESIGNED) RenderSystem.setShaderColor(0.35F, 0.35F, 0.35F, 1);
                try {
                    icon(g, mc, glyph, "glyph", f.design() == ResolvedSpell.Design.DESIGNED ? 0x55FFFF : 0x444444, 1, 1, 7);
                } finally {
                    RenderSystem.setShaderColor(1, 1, 1, 1);
                }
            });
            final String count = Integer.toString(left);
            g.flush();
            g.drawString(mc.font, count, CELL - mc.font.width(count), CELL - 8, left > 0 ? 0xFFFFFFFF : 0xFFFF6666);
        }
        if (selected) g.renderOutline(-1, -1, CELL + 2, CELL + 2, 0xFFFFFFFF);
        if (hand.keeps(i)) g.renderOutline(0, 0, CELL, CELL, 0xFFFFE070);
    }

    /** Drawn at once, over what came before and under what comes after: a mod that batches the HUD (ImmediatelyFast, in this pack)
     *  otherwise draws every fill of a layer before every texture. A fill leaves blending off, so it is put on for the texture.
     *  Its texture, {@code <namespace>:textures/cantrip/<kind>/<path>.png}; without one, a square of its colour and its letter. */
    private static void icon(final GuiGraphics g, final Minecraft mc, final ResourceLocation id, final String kind, final int colour, final int x, final int y, final int size) {
        final ResourceLocation at = id.withPath(p -> "textures/cantrip/" + kind + "/" + p + ".png");
        if (ICONS.computeIfAbsent(at, k -> mc.getResourceManager().getResource(k).isPresent())) {
            g.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.blit(at, x, y, size, size, 0, 0, 16, 16, 16, 16);
            g.flush();
            return;
        }
        g.fill(x, y, x + size, y + size, 0xFF000000 | colour);
        if (size < 12) return;
        final String name = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        final String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        g.flush();
        g.drawString(mc.font, letter, x + (size - mc.font.width(letter)) / 2, y + (size - 8) / 2, 0xFFFFFFFF);
        g.flush();
    }
}
