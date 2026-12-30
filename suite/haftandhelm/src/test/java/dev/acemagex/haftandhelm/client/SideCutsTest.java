package dev.acemagex.haftandhelm.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import dev.acemagex.haftandhelm.client.SideCuts.Cut;
import dev.acemagex.haftandhelm.client.SideCuts.Way;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Pictures are drawn as rows: a digit is the layers at that pixel, as bits (1 the tool, 2 a mark, 3 both), a dot is nothing. */
class SideCutsTest {

    private static int at(final String[] rows, final int x, final int y) {
        return rows[y].charAt(x) == '.' ? 0 : rows[y].charAt(x) - '0';
    }

    private static List<Cut> cuts(final Way way, final String... rows) {
        return SideCuts.of(rows[0].length(), rows.length, (x, y) -> at(rows, x, y)).stream().filter(c -> c.way() == way).toList();
    }

    @Test
    void aMarkOnTheEdgeCutsTheToolsSideWhereItBeginsAndEnds() {
        assertEquals(List.of(new Cut(Way.UP, 0, 0, 1, 1), new Cut(Way.UP, 0, 1, 3, 3), new Cut(Way.UP, 0, 3, 5, 1)), cuts(Way.UP, "13311", "11111"));
        assertEquals(List.of(new Cut(Way.RIGHT, 1, 0, 1, 1), new Cut(Way.RIGHT, 1, 1, 2, 3)), cuts(Way.RIGHT, "11", "13"));
    }

    @Test
    void aMarkWithinTheToolHasNoSide() {
        for (final Way way : Way.values()) {
            for (final Cut cut : cuts(way, "111", "131", "111")) assertEquals(1, cut.layers());
        }
    }

    @Test
    void aMarkThatStandsOutOfTheToolHasItsOwnSides() {
        assertEquals(List.of(new Cut(Way.RIGHT, 2, 0, 1, 2)), cuts(Way.RIGHT, "112"));
        assertEquals(List.of(new Cut(Way.LEFT, 0, 0, 1, 1)), cuts(Way.LEFT, "112"));
    }

    @Test
    void aGapEndsASide() {
        assertEquals(List.of(new Cut(Way.DOWN, 0, 0, 1, 1), new Cut(Way.DOWN, 0, 2, 3, 1)), cuts(Way.DOWN, "1.1"));
    }

    /** Pixel by pixel, by the plain words: one side, once, with every layer seen there, wherever something meets nothing. */
    @Test
    void everySideOfAnyPictureIsCutOnce() {
        final Random random = new Random(5);
        for (int n = 0; n < 300; n++) {
            final int width = 1 + random.nextInt(9);
            final int height = 1 + random.nextInt(9);
            final int[][] picture = new int[width][height];
            for (final int[] column : picture) for (int y = 0; y < height; y++) column[y] = random.nextInt(3) == 0 ? 0 : random.nextInt(8);

            final Map<String, Integer> expected = new TreeMap<>();
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    if (picture[x][y] == 0) continue;
                    if (y == 0 || picture[x][y - 1] == 0) expected.put("UP " + x + " " + y, picture[x][y]);
                    if (y == height - 1 || picture[x][y + 1] == 0) expected.put("DOWN " + x + " " + y, picture[x][y]);
                    if (x == 0 || picture[x - 1][y] == 0) expected.put("LEFT " + x + " " + y, picture[x][y]);
                    if (x == width - 1 || picture[x + 1][y] == 0) expected.put("RIGHT " + x + " " + y, picture[x][y]);
                }
            }

            final Map<String, Integer> cut = new TreeMap<>();
            for (final Cut c : SideCuts.of(width, height, (x, y) -> picture[x][y])) {
                for (int i = c.from(); i < c.to(); i++) {
                    assertNull(cut.put(c.way() + " " + (c.way().alongRow() ? i + " " + c.line() : c.line() + " " + i), c.layers()), "two sides in one place");
                }
            }
            assertEquals(expected, cut);
        }
    }
}
