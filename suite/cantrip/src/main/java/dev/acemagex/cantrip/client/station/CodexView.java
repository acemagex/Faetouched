package dev.acemagex.cantrip.client.station;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import dev.acemagex.cantrip.engine.Curios;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.PairWords;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.station.Codex;
import dev.acemagex.cantrip.station.Words;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The codex [contract 3.8]: the cuts its reader knows by gem type, and what each glyph does with them. Over the middle of the
 *  workstation, and alone when the spellbook is read. */
final class CodexView {

    private ResourceLocation gem;
    private ResourceLocation spell;
    private int scroll;
    private int most;
    private int gemScroll;
    private int gemMost;
    /** Whether the mouse was over the gem types when the last frame was drawn: the wheel moves what is under it. */
    private boolean overGems;
    /** Whether it is read by itself: at the workstation what is worn has a place of its own. */
    private final boolean alone;
    private boolean wearing;

    CodexView(final boolean alone) {
        this.alone = alone;
    }

    void wheel(final double by) {
        if (overGems) gemScroll = (int) Math.max(0, Math.min(gemMost, gemScroll - by * 12));
        else scroll = (int) Math.max(0, Math.min(most, scroll - by * 2 * Pen.LINE));
    }

    private void turn(final ResourceLocation toGem, final ResourceLocation toSpell) {
        gem = toGem;
        spell = toSpell;
        scroll = 0;
    }

    void draw(final Pen pen, final int x, final int y, final int w, final int h) {
        final PartsValue parts = CantripItems.sentParts();
        final List<Codex.GemPage> pages = Codex.pages(parts, CantripItems.CASTER.get(Minecraft.getInstance().player).known());
        pen.box(x, y, w, h, 0xFF23272E);
        pen.done();
        pen.line(Component.translatable("cantrip.codex"), x + 4, y + 4, w - 8, Pen.HEAD);
        if (alone) pen.button(Component.translatable("cantrip.station.worn"), x + w - 74, y + 2, 70, 11, wearing, this::turnToWorn);
        if (wearing) {
            overGems = false;
            most = pen.window(x + 4, y + 15, w - 8, h - 19, scroll, from -> worn(pen, x + 4, from, w - 12));
            scroll = Math.min(scroll, most);
            return;
        }
        if (pages.isEmpty()) return;
        final Codex.GemPage page = pages.stream().filter(p -> p.gem().equals(gem)).findFirst().orElse(pages.get(0));
        final int side = 74;
        overGems = pen.over(x, y, side + 8, h);
        gemMost = pen.window(x + 4, y + 15, side + 4, h - 19, gemScroll, from -> {
            int at = from;
            for (final Codex.GemPage p : pages) {
                pen.button(Component.translatable("cantrip.codex.gem", Words.name("gem", p.gem()), p.cuts().size(), p.cuts().size() + p.unknown()), x + 4, at, side, 11, p == page, () -> turn(p.gem(), null));
                at += 12;
            }
            return at;
        });
        gemScroll = Math.min(gemScroll, gemMost);
        final int rx = x + side + 10;
        final int rw = w - side - 14;
        most = pen.window(rx, y + 15, rw, h - 19, scroll, from -> page(pen, page, rx, from, rw - 4));
        scroll = Math.min(scroll, most);
    }

    private void turnToWorn() {
        wearing = !wearing;
        scroll = 0;
    }

    /** Each effect that something worn belongs to, whether it is whole, and what the pack says of each thing. */
    private static int worn(final Pen pen, final int x, final int from, final int w) {
        final List<Curios.Worn> all = CantripItems.sentCurios().worn(Minecraft.getInstance().player);
        if (all.isEmpty()) return pen.wrap(Component.translatable("cantrip.station.nothing_worn"), x, from, w, Pen.DIM);
        int y = from;
        for (final Curios.Worn one : all) {
            y = pen.wrap(Component.literal(one.whole() ? "✔ " : "! ").append(Words.worn(one)), x, y, w, one.whole() ? Pen.GOOD : Pen.WARN);
            for (final ResourceLocation id : one.sources()) y = said(pen, true, id, x + 5, y, w - 5);
            for (final ResourceLocation id : one.results()) y = said(pen, false, id, x + 5, y, w - 5);
            y += 3;
        }
        return y;
    }

    private static int said(final Pen pen, final boolean source, final ResourceLocation id, final int x, final int y, final int w) {
        return Words.curio(source, id).map(own -> pen.wrap(own, x, y, w, Pen.WHITE)).orElse(y);
    }

    private int page(final Pen pen, final Codex.GemPage page, final int x, final int from, final int w) {
        int y = from;
        final PairWords words = CantripItems.sentPairs();
        for (final Codex.Cut c : page.cuts()) {
            final boolean open = c.spell().equals(spell) || spell == null && page.cuts().get(0) == c;
            pen.button(Words.name("spell", c.spell()), x, y, w, 11, open, () -> turn(page.gem(), c.spell()));
            y += 13;
            if (!open) continue;
            if (c.glyphs().isEmpty()) y = pen.wrap(Component.translatable("cantrip.codex.no_glyph"), x + 4, y, w - 4, Pen.DIM);
            for (final ResourceLocation glyph : c.glyphs()) {
                pen.line(Words.name("glyph", glyph), x + 4, y, w - 4, Pen.GOOD);
                y += Pen.LINE;
                final Optional<PairWords.Pair> p = words.of(c.spell(), glyph);
                if (p.isPresent()) for (final Component line : Words.pair(p.get())) y = pen.wrap(line, x + 9, y, w - 9, Pen.WHITE);
                y += 2;
            }
            y += 2;
        }
        if (page.unknown() > 0) y = pen.wrap(Component.translatable("cantrip.codex.unknown", page.unknown()), x, y + 2, w, Pen.DIM);
        return y;
    }

    /** The spellbook is opened: the codex on a screen of its own. Nothing is asked of the server. */
    static void open() {
        final CodexView view = new CodexView(true);
        final Board board = new Board(260, 200, (pen, b) -> {
            pen.box(0, 0, 260, 200, 0xFF6B7380);
            pen.box(1, 1, 258, 198, 0xFF2B3038);
            view.draw(pen, 4, 4, 252, 192);
        }, view::wheel);
        Minecraft.getInstance().setScreen(new ModularUIScreen(new ModularUI(UI.of(board), Minecraft.getInstance().player), Component.translatable("cantrip.codex")));
    }
}
