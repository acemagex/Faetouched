package dev.acemagex.heddle.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.client.TextSize;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;

/**
 * Where the rows of a text stand (0.25.0), in the font's pixels: x to the right and y down from the middle of the text's
 * top edge. Plain sums; the font itself is handed in, so a test needs none. {@code T} is a row of words as the font takes
 * it. Internal.
 *
 * @param left   the left edge of the whole, its backing included
 * @param right  its right edge
 * @param bottom its bottom edge; its top edge is 0
 */
record TextLayout<T>(List<Row<T>> rows, float left, float right, float bottom) {

    /** A row's height in pixels: a letter's 9 and one between two rows, as the game sets a sign or a text display. */
    static final int ROW = 10;
    /** How far a backing reaches past the words on each side, in pixels. */
    static final int MARGIN = 2;

    /** One row: its words, their left edge and top, and how wide they are. */
    record Row<T>(T words, float x, float y, int wide) { }

    /** A pixel's size in blocks, before the pose's scale. */
    static float pixel(final Drawing.Text t) {
        return t.row() / ROW;
    }

    /** A sheet too faint to see has its margins too, so that nothing moves while one fades. */
    private static int margin(final Drawing.Text t) {
        return t.backing() >>> 24 == 0 ? 0 : MARGIN;
    }

    /** How many pixels a row may take: the text's width, less its backing's margins. */
    static int room(final Drawing.Text t) {
        // a hair more, so that a width of just so many pixels does not lose one to the rounding
        return Math.max(1, (int) Math.floor(t.width() / pixel(t) + 1e-3) - 2 * margin(t));
    }

    /** Whether two texts are laid out alike: everything {@link #of} reads. Where a text is and its colours are not in it. */
    static boolean alike(final Drawing.Text a, final Drawing.Text b) {
        return a.width() == b.width() && a.row() == b.row() && a.centred() == b.centred() && margin(a) == margin(b) && a.lines().equals(b.lines());
    }

    /**
     * Lays out a text. {@code split} breaks a line into rows of at most so many pixels (none for a line without words,
     * which then takes one {@code blank} row), {@code width} measures a row.
     */
    static <T> TextLayout<T> of(final Drawing.Text t, final BiFunction<Component, Integer, List<T>> split, final ToIntFunction<T> width, final T blank) {
        final int room = room(t);
        final int margin = margin(t);
        final List<T> words = new ArrayList<>();
        for (final Component line : t.lines()) {
            final List<T> rows = split.apply(line, room);
            words.addAll(rows.isEmpty() ? List.of(blank) : rows);
        }
        final List<Row<T>> rows = new ArrayList<>(words.size());
        int widest = 0;
        for (final T row : words) {
            final int wide = width.applyAsInt(row);
            widest = Math.max(widest, wide);
            rows.add(new Row<>(row, t.centred() ? -wide / 2F : -room / 2F, margin + rows.size() * ROW, wide));
        }
        final float left = t.centred() ? -widest / 2F : -room / 2F;
        return new TextLayout<>(List.copyOf(rows), left - margin, left + widest + margin, rows.size() * ROW + 2 * margin);
    }

    /** The whole in blocks, with the pose's scale. */
    TextSize size(final Drawing.Text t) {
        final float block = pixel(t) * t.pose().scale();
        return new TextSize(rows.size(), left * block, (right - left) * block, bottom * block);
    }
}
