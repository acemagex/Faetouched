package dev.acemagex.helve.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.api.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class PageTest {

    private static List<Component> cells(final int count) {
        return Collections.nCopies(count, Component.literal("x"));
    }

    private static Page page(final int heads, final List<List<Component>> rows) {
        return new Page(Component.literal("title"), cells(heads), rows);
    }

    @Test
    void aPageHasItsLimits() {
        assertEquals(Page.MAX_ROWS, page(Page.MAX_COLUMNS, Collections.nCopies(Page.MAX_ROWS, cells(Page.MAX_COLUMNS))).rows().size());
        assertThrows(IllegalArgumentException.class, () -> page(0, Collections.nCopies(Page.MAX_ROWS + 1, cells(1))));
        assertThrows(IllegalArgumentException.class, () -> page(Page.MAX_COLUMNS + 1, List.of()));
        assertThrows(IllegalArgumentException.class, () -> page(0, List.of(cells(Page.MAX_COLUMNS + 1))));
        assertThrows(IllegalArgumentException.class, () -> page(0, List.of(cells(0))));
    }

    @Test
    void whatIsSentIsWhatWasGiven() {
        final List<Component> row = new ArrayList<>(cells(1));
        final List<List<Component>> rows = new ArrayList<>(List.of(row));
        final Page p = page(0, rows);
        row.add(Component.literal("later"));
        rows.clear();
        assertEquals(List.of(cells(1)), p.rows());
        assertTrue(Page.NOTHING.isEmpty() && !p.isEmpty());
    }
}
