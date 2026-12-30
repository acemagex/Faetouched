package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** A page stays on the screen's left half, and its numbers stay whole. */
class PageBoxTest {

    @Test
    void columnsThatFitKeepTheirWidth() {
        assertArrayEquals(new int[] {90, 30, 40}, PageBox.columns(new int[] {90, 30, 40}, 176));
    }

    @Test
    void aLongNameBreaksAndTheNumbersDoNot() {
        assertArrayEquals(new int[] {114, 30, 40}, PageBox.columns(new int[] {400, 30, 40}, 200));
    }

    @Test
    void twoLongColumnsShareWhatIsLeft() {
        assertArrayEquals(new int[] {77, 77, 30}, PageBox.columns(new int[] {400, 300, 30}, 200));
    }

    @Test
    void noPageIsWiderThanItsRoom() {
        for (final int[] widest : new int[][] {{1}, {500}, {500, 500}, {10, 500, 60, 70}, {500, 500, 500, 500}}) {
            for (final int screen : new int[] {320, 426, 640, 1920}) {
                final int room = PageBox.room(screen);
                final int[] columns = PageBox.columns(widest, room);
                assertTrue(Arrays.stream(columns).allMatch(c -> c > 0), "a column of no width");
                assertTrue(Arrays.stream(columns).sum() + PageBox.GAP * (columns.length - 1) <= room, "wider than its room at " + screen);
                assertTrue(room + PageBox.BESIDE + PageBox.EDGE <= screen / 2, "over the crosshair or off the screen at " + screen);
            }
        }
    }

    @Test
    void theWheelStopsAtBothEnds() {
        assertEquals(0, PageBox.scrolled(1, -2, 48, 20));
        assertEquals(28, PageBox.scrolled(27, 2, 48, 20));
        assertEquals(0, PageBox.scrolled(5, 2, 10, 10), "a page that fits doesn't move");
    }

    @Test
    void allLinesThatAreCountedFit() {
        for (final int high : new int[] {240, 360, 1080}) assertTrue(PageBox.lines(high) * WordBox.ROW + 2 * PageBox.EDGE <= high);
    }
}
