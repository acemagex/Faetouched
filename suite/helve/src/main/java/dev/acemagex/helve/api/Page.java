package dev.acemagex.helve.api;

import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;

/**
 * Everything there is to say of a part, for a player who looks closer at it. Since 0.7.0.
 *
 * @param title what the page is about
 * @param heads what stands over the columns, the first of them included; empty for none
 * @param rows  each of at most {@value #MAX_COLUMNS} cells, what it is about first; a row of one cell runs over the whole width
 */
public record Page(Component title, List<Component> heads, List<List<Component>> rows) {

    public static final int MAX_COLUMNS = 4;
    public static final int MAX_ROWS = 128;
    public static final Page NOTHING = new Page(Component.empty(), List.of(), List.of());

    public Page {
        Objects.requireNonNull(title, "title");
        heads = List.copyOf(heads);
        rows = rows.stream().map(List::copyOf).toList();
        if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("at most " + MAX_ROWS + " rows, not " + rows.size());
        if (heads.size() > MAX_COLUMNS) throw new IllegalArgumentException("at most " + MAX_COLUMNS + " columns, not " + heads.size());
        for (final List<Component> row : rows) {
            if (row.isEmpty() || row.size() > MAX_COLUMNS) throw new IllegalArgumentException("a row has 1 to " + MAX_COLUMNS + " cells, not " + row.size());
        }
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }
}
