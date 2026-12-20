package dev.acemagex.cantrip.client.station;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * Draws one frame of a screen of Cantrip's, from a corner of its own, with small text; and remembers where what it drew can be
 * clicked or has more to say. Made anew each frame: what is on the screen and what answers the mouse are always the same thing.
 */
final class Pen {

    /** Two thirds: at GUI scale 3 each of the font's dots is two of the screen's, so it stays sharp ("170 - A", the author, 2026-12-16). */
    static final float SMALL = 2F / 3F;
    /** A line of small text with the space under it. */
    static final int LINE = 8;

    static final int WHITE = 0xFFE6E6E6;
    static final int DIM = 0xFF8D939C;
    static final int GOOD = 0xFF7FE0D8;
    static final int WARN = 0xFFF0C060;
    static final int BAD = 0xFFF08080;
    static final int UP = 0xFF8FE08F;
    static final int DOWN = 0xFFF09A8A;
    static final int HEAD = 0xFFFFFFFF;

    /** Whether an icon is there, asked of the resources once, and again after they are loaded anew. */
    private static final Map<ResourceLocation, Boolean> ICONS = new HashMap<>();

    static void forgetIcons() {
        ICONS.clear();
    }

    private record Spot(int x, int y, int w, int h, Runnable click, List<Component> tip) {
        boolean has(final double mx, final double my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    final GuiGraphics g;
    private final Font font = Minecraft.getInstance().font;
    private final int left;
    private final int top;
    final int mouseX;
    final int mouseY;
    private final List<Spot> spots = new ArrayList<>();
    /** Only what is drawn inside it answers the mouse; null: all of it. */
    private int[] window;

    /** @param mouseX the mouse, on the whole screen as are {@code left} and {@code top} */
    Pen(final GuiGraphics g, final int left, final int top, final int mouseX, final int mouseY) {
        this.g = g;
        this.left = left;
        this.top = top;
        this.mouseX = mouseX - left;
        this.mouseY = mouseY - top;
    }

    boolean over(final int x, final int y, final int w, final int h) {
        return mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
    }

    void box(final int x, final int y, final int w, final int h, final int colour) {
        g.fill(left + x, top + y, left + x + w, top + y + h, colour);
    }

    void outline(final int x, final int y, final int w, final int h, final int colour) {
        g.renderOutline(left + x, top + y, w, h, colour);
    }

    /** What has been drawn so far goes to the screen: a mod that batches the GUI draws every box of a batch before every letter. */
    void done() {
        g.flush();
    }

    private static int wide(final Font font, final FormattedText t) {
        return (int) Math.ceil(font.width(t) * SMALL);
    }

    int wide(final Component t) {
        return wide(font, t);
    }

    private void put(final FormattedCharSequence t, final int x, final int y, final int colour) {
        g.pose().pushPose();
        try {
            g.pose().translate(left + x, top + y, 0);
            g.pose().scale(SMALL, SMALL, 1);
            g.drawString(font, t, 0, 0, colour, false);
        } finally {
            g.pose().popPose();
        }
    }

    /** A line no wider than this; one that is cut short says all of itself under the mouse. */
    void line(final Component t, final int x, final int y, final int width, final int colour) {
        if (wide(t) <= width) {
            put(t.getVisualOrderText(), x, y, colour);
            return;
        }
        final FormattedText cut = FormattedText.composite(font.substrByWidth(t, (int) (width / SMALL) - font.width("...")), FormattedText.of("..."));
        put(Language.getInstance().getVisualOrder(cut), x, y, colour);
        tip(x, y - 1, width, LINE, List.of(t));
    }

    void line(final String t, final int x, final int y, final int colour) {
        put(FormattedCharSequence.forward(t, net.minecraft.network.chat.Style.EMPTY), x, y, colour);
    }

    /** Text over as many lines as it needs; the y after it. */
    int wrap(final Component t, final int x, final int y, final int width, final int colour) {
        int at = y;
        for (final FormattedCharSequence l : font.split(t, (int) (width / SMALL))) {
            put(l, x, at, colour);
            at += LINE;
        }
        return at;
    }

    /** {@code <namespace>:textures/cantrip/<kind>/<path>.png}, or a square of its colour where there is none. */
    void icon(final ResourceLocation id, final String kind, final int colour, final int x, final int y, final int size, final boolean dim) {
        final ResourceLocation at = id.withPath(p -> "textures/cantrip/" + kind + "/" + p + ".png");
        if (!ICONS.computeIfAbsent(at, k -> Minecraft.getInstance().getResourceManager().getResource(k).isPresent())) {
            box(x, y, size, size, dim ? 0xFF444444 : 0xFF000000 | colour);
            return;
        }
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (dim) RenderSystem.setShaderColor(0.35F, 0.35F, 0.35F, 1);
        try {
            g.blit(at, left + x, top + y, size, size, 0, 0, 16, 16, 16, 16);
            g.flush();
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /** Draws something that may be longer than its place, moved up by {@code scroll}; how far it could go. */
    int window(final int x, final int y, final int w, final int h, final int scroll, final java.util.function.IntUnaryOperator draw) {
        g.flush();
        g.enableScissor(left + x, top + y, left + x + w, top + y + h);
        window = new int[] {x, y, w, h};
        final int end;
        try {
            end = draw.applyAsInt(y - scroll);
            g.flush();
        } finally {
            window = null;
            g.disableScissor();
        }
        final int all = end + scroll - y;
        if (all > h) {
            final int bar = Math.max(6, h * h / all);
            box(x + w - 2, y + (h - bar) * Math.min(scroll, all - h) / (all - h), 2, bar, 0xFF6B7380);
        }
        return Math.max(0, all - h);
    }

    private void spot(final int x, final int y, final int w, final int h, final Runnable click, final List<Component> tip) {
        if (window != null) {
            final int y0 = Math.max(y, window[1]);
            final int y1 = Math.min(y + h, window[1] + window[3]);
            if (y1 > y0) spots.add(new Spot(x, y0, w, y1 - y0, click, tip));
            return;
        }
        spots.add(new Spot(x, y, w, h, click, tip));
    }

    void tip(final int x, final int y, final int w, final int h, final List<Component> lines) {
        spot(x, y, w, h, null, lines);
    }

    /** A button: a click anywhere on it does its work. */
    void button(final Component t, final int x, final int y, final int w, final int h, final boolean on, final Runnable click) {
        box(x, y, w, h, on ? 0xFF8FA0BB : 0xFF6B7380);
        box(x + 1, y + 1, w - 2, h - 2, over(x, y, w, h) ? 0xFF5A6474 : on ? 0xFF4A5568 : 0xFF3A414C);
        done();
        line(t, x + 4, y + (h - 6) / 2, w - 6, WHITE);
        spot(x, y, w, h, click, List.of());
    }

    void click(final int x, final int y, final int w, final int h, final Runnable click) {
        spot(x, y, w, h, click, List.of());
    }

    // ---- asked after the frame ----

    boolean clicked(final double screenX, final double screenY) {
        for (int i = spots.size() - 1; i >= 0; i--) {
            if (spots.get(i).click() == null || !spots.get(i).has(screenX - left, screenY - top)) continue;
            spots.get(i).click().run();
            return true;
        }
        return false;
    }

    List<Component> tipUnderMouse() {
        for (int i = spots.size() - 1; i >= 0; i--) if (!spots.get(i).tip().isEmpty() && spots.get(i).has(mouseX, mouseY)) return spots.get(i).tip();
        return List.of();
    }
}
