package dev.acemagex.helve.client;

import dev.acemagex.helve.api.Page;
import dev.acemagex.helve.surface.SurfaceMessages;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Draws a part's page while the player looks closer: left of the crosshair, since the words stand to its right. On the screen like them,
 * so nothing in the world covers it. The mouse wheel turns a page that is longer than the screen.
 */
final class PageDraw {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFA8A8A8;
    private static final int BACKING = 0xB0000000;

    /** @param cells one for each column, or a single one over the whole width */
    private record Line(List<FormattedCharSequence> cells) {
    }

    private record Laid(SurfaceMessages.Pages of, int screenWide, int[] columns, int wide, List<Line> heads, List<Line> rows) {
    }

    private final Looking looking;
    private Laid laid;
    private int top;
    private int shown;

    PageDraw(final Looking looking) {
        this.looking = looking;
    }

    void screen(final GuiGraphics g) {
        final Minecraft mc = Minecraft.getInstance();
        final Optional<SurfaceMessages.Pages> now = looking.page().filter(p -> !p.page().isEmpty());
        if (now.isEmpty()) {
            laid = null;
            return;
        }
        if (mc.options.hideGui || mc.screen != null) return;
        final SurfaceMessages.Pages of = now.get();
        if (laid == null || !laid.of().id().equals(of.id()) || !laid.of().part().equals(of.part())) top = 0;
        if (laid == null || laid.of() != of || laid.screenWide() != g.guiWidth()) laid = lay(mc.font, of, g.guiWidth());

        final int fits = PageBox.lines(g.guiHeight()) - laid.heads().size();
        shown = Math.max(1, Math.min(laid.rows().size(), fits));
        top = PageBox.scrolled(top, 0, laid.rows().size(), shown);
        final int high = (laid.heads().size() + shown) * WordBox.ROW;
        final int x = Math.max(PageBox.EDGE, g.guiWidth() / 2 - PageBox.BESIDE - laid.wide());
        final int y = Math.max(PageBox.EDGE, (g.guiHeight() - high) / 2);
        g.fill(x - 3, y - 2, x + laid.wide() + 3, y + high, BACKING);
        int at = y;
        for (int i = 0; i < laid.heads().size(); i++, at += WordBox.ROW) write(g, mc.font, laid.heads().get(i), x, at, i == 0 ? WHITE : GREY);
        for (int i = 0; i < shown; i++, at += WordBox.ROW) write(g, mc.font, laid.rows().get(top + i), x, at, WHITE);
        if (shown < laid.rows().size()) {
            // Beside the rows: which of them these are.
            final int from = y + laid.heads().size() * WordBox.ROW;
            final int whole = shown * WordBox.ROW;
            final int bar = Math.max(6, whole * shown / laid.rows().size());
            final int down = (whole - bar) * top / (laid.rows().size() - shown);
            g.fill(x + laid.wide() + 1, from + down, x + laid.wide() + 2, from + down + bar, WHITE);
        }
    }

    /** Before the hotbar has it. */
    void scrolled(final InputEvent.MouseScrollingEvent e) {
        if (laid == null || Minecraft.getInstance().screen != null || shown >= laid.rows().size() || e.getScrollDeltaY() == 0) return;
        top = PageBox.scrolled(top, e.getScrollDeltaY() > 0 ? -2 : 2, laid.rows().size(), shown);
        e.setCanceled(true);
    }

    private void write(final GuiGraphics g, final Font font, final Line line, final int x, final int y, final int colour) {
        int at = x;
        for (int i = 0; i < line.cells().size(); i++) {
            g.drawString(font, line.cells().get(i), at, y, colour);
            if (i < laid.columns().length) at += laid.columns()[i] + PageBox.GAP;
        }
    }

    private static Laid lay(final Font font, final SurfaceMessages.Pages of, final int screenWide) {
        final Page page = of.page();
        final int room = PageBox.room(screenWide);
        final List<List<Component>> all = new ArrayList<>(page.rows());
        all.add(page.heads());
        final int[] widest = new int[Math.max(1, all.stream().mapToInt(List::size).max().orElse(1))];
        for (final List<Component> row : all) if (row.size() > 1) {
            for (int i = 0; i < row.size(); i++) widest[i] = Math.max(widest[i], font.width(row.get(i)));
        }
        final int[] columns = PageBox.columns(widest, room);
        int wide = Arrays.stream(columns).sum() + PageBox.GAP * (columns.length - 1);
        wide = Math.max(wide, Math.min(room, font.width(page.title())));
        for (final List<Component> row : all) if (row.size() == 1) wide = Math.max(wide, Math.min(room, font.width(row.getFirst())));

        final List<Line> heads = new ArrayList<>(lines(font, List.of(page.title()), columns, wide));
        if (!page.heads().isEmpty()) heads.addAll(lines(font, page.heads(), columns, wide));
        final List<Line> rows = new ArrayList<>();
        for (final List<Component> row : page.rows()) rows.addAll(lines(font, row, columns, wide));
        return new Laid(of, screenWide, columns, wide, heads, rows);
    }

    /** One row as the lines it takes: a cell too long for its column goes on under itself. */
    private static List<Line> lines(final Font font, final List<Component> row, final int[] columns, final int wide) {
        final List<List<FormattedCharSequence>> cells = new ArrayList<>();
        for (int i = 0; i < row.size(); i++) cells.add(font.split(row.get(i), Math.max(1, row.size() == 1 ? wide : columns[i])));
        final int high = Math.max(1, cells.stream().mapToInt(List::size).max().orElse(1));
        final List<Line> out = new ArrayList<>();
        for (int n = 0; n < high; n++) {
            final int line = n;
            out.add(new Line(cells.stream().map(c -> line < c.size() ? c.get(line) : FormattedCharSequence.EMPTY).toList()));
        }
        return out;
    }
}
