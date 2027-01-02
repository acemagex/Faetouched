package dev.acemagex.wicket.client;

import dev.acemagex.wicket.picture.Rise;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * What a player sees from the end of the game's loading until they stand in the castle: the castle by night, whose windows light
 * up one by one. It asks how far the castle is with every picture and decides nothing by itself: whoever opened it opens what
 * comes next.
 *
 * <p>It is silent. A sound for each window that lights up belongs in {@link #paint}, where {@link Rise#shown()} passes the next
 * one, and a low hum for the whole of it in {@code added()} and {@code removed()}.
 */
final class WakingScreen extends Screen {

    static final int TITLE = 0xFFF3ECFF, LINE = 0xFFB4B9E0, FOOT = 0xFFC3C8EA;

    private final DoubleSupplier progress;
    private final Supplier<Component> line;
    private final Runnable skip;
    private final Rise rise = new Rise();
    private final Component foot = Component.translatable("wicket.waking.escape");
    /** The line as it was last cut to the width it had then. */
    private Component told;
    private int wrapped;
    private List<FormattedCharSequence> rows = List.of();

    /**
     * @param progress how far the castle is, 0 to 1. It may stand still, jump or go back: what is drawn does none of that
     * @param line     what is being done, or an empty one
     * @param skip     what Escape does. It opens the next screen itself
     */
    WakingScreen(final DoubleSupplier progress, final Supplier<Component> line, final Runnable skip) {
        super(Component.translatable("wicket.waking.title"));
        this.progress = progress;
        this.line = line;
        this.skip = skip;
    }

    /** How far the castle is in the picture, 0 to 1: at 1 the last window is lit. It comes about a second after what is known. */
    double shown() {
        return rise.shown();
    }

    @Override
    public void render(final GuiGraphics g, final int mouseX, final int mouseY, final float partialTick) {
        paint(g, width, height, true);
    }

    /** The picture and its words without the line at the foot: for a screen of the game's that stands between this one and the castle. */
    void paint(final GuiGraphics g, final int wide, final int high) {
        paint(g, wide, high, false);
    }

    /** @param escape whether Escape leads to the ordinary title just now, which the line at the foot then says */
    void paint(final GuiGraphics g, final int wide, final int high, final boolean escape) {
        paint(g, wide, high, escape, 1);
    }

    /** @param words how much of the words is there, 0 to 1: they go before the picture does */
    void paint(final GuiGraphics g, final int wide, final int high, final boolean escape, final double words) {
        Backdrop.get().waking(g, rise, progress.getAsDouble());
        // the game takes the very faintest for full
        if (words >= 0.05) words(g, wide, high, escape, words);
    }

    private void words(final GuiGraphics g, final int wide, final int high, final boolean escape, final double there) {
        // not this screen's own: it may never have been open itself
        final Font words = Minecraft.getInstance().font;
        final Component now = line.get();
        if (wide != wrapped || !now.equals(told)) {
            told = now;
            wrapped = wide;
            rows = words.split(now, wide - 24);
        }
        final int lines = Math.min(2, rows.size()), tall = Math.round(9 * size(title, wide)) + 5;
        // with large letters there is less room below a picture that holds the words low
        final int top = Math.min((int) (high * Backdrop.get().words()), high - tall - 10 * lines - 3), below = top + tall;
        heading(g, title, wide, top, faint(TITLE, there));
        int widest = 0;
        for (int i = 0; i < lines; i++) {
            g.drawCenteredString(words, rows.get(i), wide / 2, below + 10 * i, faint(LINE, there));
            widest = Math.max(widest, words.width(rows.get(i)));
        }
        if (!escape) return;
        // under the words, or in the corner beside them, or in the one above
        final int left = wide - words.width(foot) - 8;
        if (below + 10 * lines <= high - 18) g.drawCenteredString(words, foot, wide / 2, high - 16, faint(FOOT, there));
        else g.drawString(words, foot, left, (wide + widest) / 2 + 12 <= left ? high - 13 : 8, faint(FOOT, there));
    }

    private static int faint(final int colour, final double there) {
        return colour & 0xFFFFFF | (int) (255 * there) << 24;
    }

    /** Words half as large again as the rest, as far as they fit, in whole points of the screen. Gives how high they are. */
    static int heading(final GuiGraphics g, final Component words, final int wide, final int top) {
        return heading(g, words, wide, top, TITLE);
    }

    private static int heading(final GuiGraphics g, final Component words, final int wide, final int top, final int colour) {
        final Font font = Minecraft.getInstance().font;
        final float fits = size(words, wide);
        g.pose().pushPose();
        g.pose().translate(wide / 2, top, 0);
        g.pose().scale(fits, fits, 1);
        g.drawString(font, words, -font.width(words) / 2, 0, colour);
        g.pose().popPose();
        return Math.round(9 * fits);
    }

    private static float size(final Component words, final int wide) {
        final double letters = Minecraft.getInstance().getWindow().getGuiScale();
        final float size = (float) (Math.max(letters + 1, Math.floor(letters * 1.5)) / letters);
        return Minecraft.getInstance().font.width(words) * size < wide - 16 ? size : 1;
    }

    @Override
    public Component getNarrationMessage() {
        return CommonComponents.joinForNarration(title, foot);
    }

    /** There is nothing to choose here. */
    @Override
    protected boolean shouldNarrateNavigation() {
        return false;
    }

    @Override
    public void onClose() {
        skip.run();
    }
}
