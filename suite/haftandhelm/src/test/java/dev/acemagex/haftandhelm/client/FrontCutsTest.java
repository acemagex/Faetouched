package dev.acemagex.haftandhelm.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.haftandhelm.client.FrontCuts.Need;
import dev.acemagex.haftandhelm.client.FrontCuts.Piece;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Pictures are drawn as rows: # is seen, a dot is clear, x is hidden by a later layer. */
class FrontCutsTest {

    private static List<Piece> pieces(final String... rows) {
        return FrontCuts.of(rows[0].length(), rows.length, (x, y) -> switch (rows[y].charAt(x)) {
            case '#' -> Need.DRAWN;
            case 'x' -> Need.HIDDEN;
            default -> Need.CLEAR;
        });
    }

    @Test
    void aSolidMarkHidesEveryLayerUnderIt() {
        assertEquals(0b100, FrontCuts.drawn(0b111, 0b111));
        assertEquals(0b010, FrontCuts.drawn(0b011, 0b011));
        assertEquals(0b001, FrontCuts.drawn(0b001, 0b001));
        assertEquals(0, FrontCuts.drawn(0, 0));
    }

    @Test
    void aHalfClearMarkLetsTheNextSolidLayerThrough() {
        assertEquals(0b110, FrontCuts.drawn(0b111, 0b011));
        assertEquals(0b111, FrontCuts.drawn(0b111, 0b001));
        assertEquals(0b110, FrontCuts.drawn(0b110, 0b000));
    }

    @Test
    void nothingHiddenIsOnePiece() {
        assertEquals(List.of(new Piece(0, 0, 3, 3)), pieces("#..", "###", "..#"));
    }

    @Test
    void theToolIsCutAroundAMark() {
        assertEquals(Set.of(new Piece(0, 0, 3, 1), new Piece(0, 1, 1, 2), new Piece(2, 1, 3, 2), new Piece(0, 2, 3, 3)), new HashSet<>(pieces("###", "#x#", "###")));
    }

    @Test
    void aRowWithNothingToDrawHasNoPiece() {
        assertEquals(List.of(new Piece(0, 1, 2, 2)), pieces("..", "##", "..", "x."));
    }

    /** Any stack of layers: each pixel shows what it should, once, and never two solid pixels in one place. */
    @Test
    void anyStackIsDrawnOnce() {
        final Random random = new Random(7);
        for (int n = 0; n < 400; n++) {
            final int width = 1 + random.nextInt(9);
            final int height = 1 + random.nextInt(9);
            final int count = 1 + random.nextInt(4);
            final int[][] seen = new int[width][height];
            final int[][] solid = new int[width][height];
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    seen[x][y] = random.nextInt(1 << count) & (random.nextInt(4) == 0 ? 0 : -1);
                    solid[x][y] = random.nextInt(3) == 0 ? seen[x][y] & random.nextInt(1 << count) : seen[x][y];
                }
            }
            final int[][] held = new int[width][height];
            for (int layer = 0; layer < count; layer++) {
                final int bit = 1 << layer;
                for (final Piece piece : FrontCuts.of(width, height, (x, y) -> (seen[x][y] & bit) == 0 ? Need.CLEAR : (FrontCuts.drawn(seen[x][y], solid[x][y]) & bit) == 0 ? Need.HIDDEN : Need.DRAWN)) {
                    for (int x = piece.x0(); x < piece.x1(); x++) {
                        for (int y = piece.y0(); y < piece.y1(); y++) {
                            if ((seen[x][y] & bit) == 0) continue;
                            assertEquals(0, held[x][y] & bit, "a pixel in two pieces");
                            held[x][y] |= bit;
                        }
                    }
                }
            }
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    assertTrue(Integer.bitCount(held[x][y] & solid[x][y]) <= 1, "two solid pixels in one place");
                    // by the plain words: from the top down, each layer seen, until one is solid
                    int expected = 0;
                    for (int layer = count - 1; layer >= 0; layer--) {
                        if ((seen[x][y] >> layer & 1) == 0) continue;
                        expected |= 1 << layer;
                        if ((solid[x][y] >> layer & 1) != 0) break;
                    }
                    assertEquals(expected, held[x][y]);
                }
            }
        }
    }
}
