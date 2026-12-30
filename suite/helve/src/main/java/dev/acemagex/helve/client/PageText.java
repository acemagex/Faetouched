package dev.acemagex.helve.client;

import dev.acemagex.helve.api.Page;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A page as the lines of one text, broken to its room. Its columns are set by spaces, so a sheet in the world needs no more than one
 * drawing, and its letters and their backing can't cover each other. Widths are the font's pixels.
 *
 * @param heads the title and the heads of the columns
 * @param wide  the widest line may be
 */
record PageText(List<Component> heads, List<Component> rows, int wide) {

    private static final int MOST_HEADS = 8;

    /** The font, as far as a layout asks it. */
    interface Letters {
        int width(Component words);

        /** Rows of at most so many pixels, their styles kept; none for no words. */
        List<Component> split(Component words, int room);
    }

    static PageText of(final Page page, final int room, final Letters font) {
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

        final List<Component> heads = new ArrayList<>(lines(List.of(page.title()), columns, wide, font));
        if (!page.heads().isEmpty()) for (final Component line : lines(page.heads(), columns, wide, font)) heads.add(Component.empty().append(line).withStyle(ChatFormatting.GRAY));
        final List<Component> rows = new ArrayList<>();
        for (final List<Component> row : page.rows()) rows.addAll(lines(row, columns, wide, font));
        return new PageText(List.copyOf(heads.subList(0, Math.min(heads.size(), MOST_HEADS))), List.copyOf(rows), wide);
    }

    /** One row as the lines it takes: a cell too long for its column goes on under itself. */
    private static List<Component> lines(final List<Component> row, final int[] columns, final int wide, final Letters font) {
        final List<List<Component>> cells = new ArrayList<>();
        for (int i = 0; i < row.size(); i++) cells.add(font.split(row.get(i), Math.max(1, row.size() == 1 ? wide : columns[i])));
        final int high = Math.max(1, cells.stream().mapToInt(List::size).max().orElse(1));
        final int plain = Math.max(1, font.width(Component.literal(" ")));
        final int bold = Math.max(1, font.width(Component.literal(" ").withStyle(ChatFormatting.BOLD)));
        final List<Component> out = new ArrayList<>();
        for (int n = 0; n < high; n++) {
            final MutableComponent line = Component.empty();
            int begins = 0;
            for (int i = 0; i < cells.size(); i++) {
                if (n < cells.get(i).size()) {
                    line.append(pad(begins - font.width(line), plain, bold));   // from where the line is, so that no pixel short is carried on
                    line.append(cells.get(i).get(n));
                }
                begins += columns[i] + PageBox.GAP;
            }
            out.add(line);
        }
        return out;
    }

    /** So many pixels of nothing, or a few less. A space is 4 wide and a bold one 5, which make every width from 12 on. */
    static Component pad(final int pixels, final int plain, final int bold) {
        for (int wide = pixels; wide > 0; wide--) {
            for (int thick = 0; thick < plain && thick * bold <= wide; thick++) if ((wide - thick * bold) % plain == 0) {
                return Component.literal(" ".repeat((wide - thick * bold) / plain)).append(Component.literal(" ".repeat(thick)).withStyle(ChatFormatting.BOLD));
            }
        }
        return Component.empty();
    }
}
