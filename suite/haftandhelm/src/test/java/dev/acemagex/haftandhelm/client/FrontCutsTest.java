package dev.acemagex.haftandhelm.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.acemagex.haftandhelm.client.FrontCuts.Piece;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Pictures are drawn as rows: a digit is the set of layers drawn there, as bits (1 the tool, 2 a mark, 3 both), and a dot is nothing. */
class FrontCutsTest {

    private static List<Piece> pieces(final String... rows) {
        return FrontCuts.of(rows[0].length(), rows.length, (x, y) -> rows[y].charAt(x) == '.' ? 0 : rows[y].charAt(x) - '0');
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
    void aToolAloneIsOnePiece() {
        assertEquals(List.of(new Piece(0, 0, 3, 3, 1)), pieces("1..", "111", "..1"));
    }

    @Test
    void theToolIsCutAroundAMark() {
        assertEquals(Set.of(new Piece(0, 0, 3, 1, 1), new Piece(0, 1, 1, 2, 1), new Piece(2, 1, 3, 2, 1), new Piece(0, 2, 3, 3, 1), new Piece(1, 1, 2, 2, 2)), new HashSet<>(pieces("111", "121", "111")));
    }

    /** The clear rest of a mark's picture is no piece of it: a glint would show there, over the tool's own. */
    @Test
    void aMarkHasNoFaceOverTheTool() {
        assertEquals(Set.of(new Piece(0, 0, 1, 1, 2), new Piece(1, 0, 3, 1, 1), new Piece(3, 0, 5, 1, 2)), new HashSet<>(pieces("2112.")));
    }

    @Test
    void layersDrawnTogetherShareAPiece() {
        final List<Piece> pieces = pieces("133");
        assertEquals(List.of(new Piece(0, 0, 1, 1, 1), new Piece(1, 0, 3, 1, 3)), pieces);
        assertEquals(List.of(true, true, false), List.of(pieces.get(1).shows(0), pieces.get(1).shows(1), pieces.get(1).shows(2)));
    }

    @Test
    void aRowWithNothingToDrawHasNoPiece() {
        assertEquals(List.of(new Piece(0, 1, 2, 2, 1)), pieces("..", "11", ".."));
    }

    /** Any stack of layers: where anything is drawn there is one piece, and it holds the layers seen there and no other. */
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
            final List<Piece> pieces = FrontCuts.of(width, height, (x, y) -> FrontCuts.drawn(seen[x][y], solid[x][y]));
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    // by the plain words: from the top down, each layer seen, until one is solid
                    int expected = 0;
                    for (int layer = count - 1; layer >= 0; layer--) {
                        if ((seen[x][y] >> layer & 1) == 0) continue;
                        expected |= 1 << layer;
                        if ((solid[x][y] >> layer & 1) != 0) break;
                    }
                    if (expected == 0) continue;
                    final int column = x;
                    final int row = y;
                    assertEquals(List.of(expected), pieces.stream().filter(p -> p.x0() <= column && column < p.x1() && p.y0() <= row && row < p.y1()).map(Piece::layers).toList());
                }
            }
        }
    }
}
